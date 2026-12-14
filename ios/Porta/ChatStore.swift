import Foundation
import Security
import CryptoKit
import SwiftUI

struct Line: Identifiable, Codable {
    var id = UUID()
    let role: String
    let content: String
    var thought: Thought? = nil
}

struct Conversation: Identifiable, Codable {
    var id = UUID()
    var messages: [Line] = []
    var name: String?
    var updated: Date?
    var pinned: Bool?
    var removed: Bool?
    var title: String {
        if let name, !name.isEmpty { return name }
        return messages.first?.content ?? "新对话"
    }
}

struct Service: Codable {
    var base = ""
    var key = ""
    var model = ""

    func endpoint() throws -> URL {
        guard var parts = URLComponents(string:base), parts.scheme?.lowercased() == "https",
              let host = parts.host, !host.isEmpty, parts.user == nil, parts.password == nil,
              parts.query == nil, parts.fragment == nil, !model.isEmpty, model.count <= 160,
              !key.isEmpty, key.utf8.count <= 1024, key.utf8.allSatisfy({ (33...126).contains($0) }) else {
            throw URLError(.badURL)
        }
        while parts.path.hasSuffix("/") { parts.path.removeLast() }
        if !parts.path.hasSuffix("/v1") { parts.path += "/v1" }
        parts.path += "/chat/completions"
        guard let url = parts.url else { throw URLError(.badURL) }
        return url
    }

    private static var query: [String:Any] {
        [kSecClass as String:kSecClassGenericPassword,
         kSecAttrService as String:"com.hlhaya.porta.mobile",
         kSecAttrAccount as String:"chat"]
    }

    static func read() throws -> Self {
        var match = query
        match[kSecReturnData as String] = true
        var item: CFTypeRef?
        let status = SecItemCopyMatching(match as CFDictionary,&item)
        if status == errSecItemNotFound { return Service() }
        guard status == errSecSuccess, let data = item as? Data else { throw CocoaError(.fileReadNoPermission) }
        return try JSONDecoder().decode(Self.self,from:data)
    }

    func write() throws {
        _ = try endpoint()
        let fields: [String:Any] = [
            kSecAttrAccessible as String:kSecAttrAccessibleWhenUnlockedThisDeviceOnly,
            kSecValueData as String:try JSONEncoder().encode(self)
        ]
        var status = SecItemUpdate(Self.query as CFDictionary,fields as CFDictionary)
        if status == errSecItemNotFound {
            let payload = Self.query.merging(fields) { _,v in v }
            status = SecItemAdd(payload as CFDictionary,nil)
        }
        guard status == errSecSuccess else { throw CocoaError(.fileWriteNoPermission) }
    }

    static func clear() throws {
        let status = SecItemDelete(query as CFDictionary)
        guard status == errSecSuccess || status == errSecItemNotFound else {
            throw CocoaError(.fileWriteNoPermission)
        }
    }
}

final class NoRedirect: NSObject, URLSessionTaskDelegate {
    func urlSession(_ session: URLSession, task: URLSessionTask,
                    willPerformHTTPRedirection response: HTTPURLResponse, newRequest request: URLRequest,
                    completionHandler: @escaping (URLRequest?) -> Void) {
        completionHandler(nil)
    }
}

struct Thought: Codable, Equatable {
    let summary: Bool
    let text: String
    var title: String { summary ? "思考摘要" : "思考过程" }
}

private struct ThoughtBuffer {
    private var key: String?
    private var text = ""
    private var clipped = false
    var value: Thought? {
        guard let key else { return nil }
        return Thought(summary:key == "reasoning_summary",text:text)
    }
    mutating func append(_ fields: [String:Any]) -> Bool {
        if clipped { return false }
        if key == nil {
            key = ["reasoning_summary","reasoning_content"].first { name in
                guard let s = fields[name] as? String else { return false }
                return !s.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty
            }
        }
        guard let key, let part = fields[key] as? String, !part.isEmpty else { return false }
        let room = 8192 - text.utf16.count
        if part.utf16.count <= room { text += part }
        else {
            var prefix = Array(part.utf16.prefix(room))
            if let last = prefix.last, (0xD800...0xDBFF).contains(last) { prefix.removeLast() }
            text += String(decoding:prefix,as:UTF16.self) + "…"
            clipped = true
        }
        return true
    }
}

private enum Reply {
    static func ask(_ service: Service, previous: [Line], draft: String, stream: Bool,
                    progress: @MainActor (String, Thought?) -> Void) async throws -> (String, Thought?) {
        var request = URLRequest(url:try service.endpoint(),timeoutInterval:90)
        request.httpMethod = "POST"
        request.setValue("Bearer " + service.key,forHTTPHeaderField:"Authorization")
        request.setValue("application/json",forHTTPHeaderField:"Content-Type")
        request.setValue(stream ? "text/event-stream, application/json" : "application/json",forHTTPHeaderField:"Accept")
        var messages = previous.suffix(20).map { ["role":$0.role,"content":$0.content] }
        messages.append(["role":"user","content":draft])
        request.httpBody = try JSONSerialization.data(withJSONObject:[
            "model":service.model,"stream":stream,"messages":messages
        ])
        let config = URLSessionConfiguration.ephemeral
        config.httpShouldSetCookies = false
        config.urlCache = nil
        let session = URLSession(configuration:config,delegate:NoRedirect(),delegateQueue:nil)
        defer { session.invalidateAndCancel() }
        let (bytes,response) = try await session.bytes(for:request)
        if let http = response as? HTTPURLResponse, [401,403].contains(http.statusCode) { throw Official.Failure.denied }
        guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode)
            else { throw URLError(.badServerResponse) }
        let sse = http.mimeType?.lowercased() == "text/event-stream"
        var data = Data()
        var count = 0
        var text = ""
        var event: [String] = []
        var last = -1.0
        var notes = ThoughtBuffer()
        var complete = false
        for try await byte in bytes {
            count += 1
            guard count <= 2_097_152 else { throw URLError(.dataLengthExceedsMaximum) }
            if !sse || byte != 10 { data.append(byte); continue }
            if data.last == 13 { data.removeLast() }
            let line = String(decoding:data,as:UTF8.self).trimmingCharacters(in:CharacterSet(charactersIn:"\u{feff}"))
            data.removeAll(keepingCapacity:true)
            if line.hasPrefix("data:") { event.append(String(line.dropFirst(5))) }
            if !line.isEmpty || event.isEmpty { continue }
            let payload = event.joined(separator:"\n").trimmingCharacters(in:.whitespacesAndNewlines)
            event.removeAll(keepingCapacity:true)
            if payload == "[DONE]" { complete = true; break }
            if payload.isEmpty { continue }
            guard let part = try JSONSerialization.jsonObject(with:Data(payload.utf8)) as? [String:Any],
                  part["error"] == nil else { throw URLError(.cannotDecodeContentData) }
            guard let choice = (part["choices"] as? [[String:Any]])?.first else { continue }
            if (choice["index"] as? Int ?? 0) != 0 { continue }
            if choice["finish_reason"] is String { complete = true }
            guard let delta = choice["delta"] as? [String:Any] else { continue }
            let changed = notes.append(delta)
            let piece = delta["content"] as? String ?? ""
            if piece.isEmpty && !(changed && text.isEmpty) { continue }
            let firstText = text.isEmpty && !piece.isEmpty
            text += piece
            guard text.utf8.count <= 256000 else { throw URLError(.dataLengthExceedsMaximum) }
            let now = ProcessInfo.processInfo.systemUptime
            let interval = text.isEmpty ? 0.080 : (text.utf8.count < 8192 ? 0.032 : 0.064)
            if firstText || now - last >= interval {
                try Task.checkCancellation()
                await progress(text,notes.value)
                last = now
            }
        }
        if !sse {
            guard let data = try JSONSerialization.jsonObject(with:data) as? [String:Any],
                  let choice = (data["choices"] as? [[String:Any]])?.first,
                  let message = choice["message"] as? [String:Any],
                  let content = message["content"] as? String else { throw URLError(.cannotDecodeContentData) }
            _ = notes.append(message)
            text = content
            complete = true
        }
        guard complete, !text.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty,
              text.count <= 64000 else { throw URLError(.cannotDecodeContentData) }
        return (text,notes.value)
    }
}

@MainActor final class ChatStore: ObservableObject {
    @Published var service = Service()
    @Published var chats: [Conversation] = []
    @Published var current = Conversation()
    @Published var draft = "" { didSet { schedule() } }
    @Published var error = ""
    @Published var pending: Line?
    @Published private(set) var thought: Thought?
    private(set) var replyID = UUID()
    private(set) var sentAt: TimeInterval = 0
    @Published var locked = false
    private var task: Task<Void,Never>?
    private var drafts: [UUID:String] = [:]
    private var empty = Conversation()

    @Published private(set) var officialModels: [String] = []
    @Published private(set) var report: UsageSnapshot?
    @Published private(set) var spaceID = UUID()
    private var counts: [String:Int] = [:]
    private var suspended: (Service, Library)?
    var official: Bool { suspended != nil }
    var localDays: [UsagePoint] {
        counts.map { UsagePoint(date:$0.key, requests:$0.value) }
    }
    private func snapshot() -> Library {
        Library(chats:chats,drafts:drafts,blank:empty,selected:current.id,counts:counts)
    }
    private func restore(_ library: Library) {
        delayed?.cancel()
        chats = library.chats
        drafts = library.drafts
        counts = library.counts ?? [:]
        empty = library.blank
        current = chats.first { $0.id == library.selected && $0.removed != true } ?? empty
        draft = drafts[current.id] ?? ""
        interrupted = ""
        searchLine = nil
        pending = nil
        thought = nil
        partial = ""
        error = ""
        spaceID = UUID()
    }
    private func privateFile(_ key: String) throws -> URL {
        let digest = SHA256.hash(data:Data((Official.base + "\n" + key).utf8))
        let id = digest.map { String(format:"%02x",$0) }.joined()
        return try historyFile().deletingLastPathComponent().appending(path:"official-" + id + ".bin")
    }
    private func encryptionKey(_ key:String) -> SymmetricKey {
        SymmetricKey(data:SHA256.hash(data:Data(("Porta history v1\n" + key).utf8)))
    }
    func connect(_ key:String, models:[String], usage:UsageSnapshot?, scope:UUID) throws {
        guard scope == spaceID, pending == nil, !locked, let first = models.first else { throw CancellationError() }
        if official {
            guard service.key == key else { throw CancellationError() }
            officialModels = models
            if !models.contains(service.model) { service.model = first }
            report = usage
            return
        }
        try persist()
        let path = try privateFile(key)
        let library: Library
        if FileManager.default.fileExists(atPath:path.path) {
            let sealed = try AES.GCM.SealedBox(combined:Data(contentsOf:path))
            library = try JSONDecoder().decode(Library.self,from:AES.GCM.open(sealed,using:encryptionKey(key)))
        } else {
            let blank = Conversation()
            library = Library(chats:[],drafts:[:],blank:blank,selected:blank.id)
        }
        suspended = (service,snapshot())
        service = Service(base:Official.base,key:key,model:first)
        officialModels = models
        report = usage
        restore(library)
    }
    func leave() {
        guard let (original,library) = suspended else { return }
        task?.cancel()
        task = nil
        let saved = (try? persist()) != nil
        suspended = nil
        report = nil
        officialModels = []
        service = original
        restore(library)
        if !saved { error = "已退出授权。部分对话未保存，请检查设备存储。" }
    }
    func choose(_ model: String) {
        if official && officialModels.contains(model) && pending == nil { service.model = model }
    }
    func invalidateReport() { report = nil }
    private struct Library: Codable {
        var chats: [Conversation]
        var drafts: [UUID:String]
        var blank: Conversation
        var selected: UUID
        var counts: [String:Int]? = nil
    }
    private var delayed: Task<Void,Never>?
    private(set) var sections = StreamingSections()
    @Published var partial = "" { didSet { sections.update(partial) } }
    @Published var interrupted = ""
    @Published var searchLine: UUID?
    private func schedule() {
        delayed?.cancel()
        delayed = Task { [weak self] in
            do { try await Task.sleep(for:.milliseconds(550)) } catch { return }
            self?.flush()
        }
    }
    func flush() {
        guard !locked else { return }
        do { try persist() } catch { self.error = "无法保存本机更改，请检查存储和锁定状态。" }
    }
    func savedDraft(_ chat: Conversation) -> String {
        current.id == chat.id ? draft : drafts[chat.id] ?? ""
    }
    var newChatDraft: String { savedDraft(empty) }

    func requiresCleanup(for next: Service) -> Bool {
        guard next.key != service.key || next.base != service.base else { return false }
        // 首次设置时保留刚写下的问题。换账号前，旧草稿也由用户自行处理。
        return !chats.isEmpty || (!service.key.isEmpty && !newChatDraft.isEmpty)
    }

    private func remember() {
        drafts[current.id] = draft.isEmpty ? nil : draft
    }
    func rename(_ item: Conversation, to title: String) {
        update(item) { $0.name = String(title.trimmingCharacters(in:.whitespacesAndNewlines).prefix(80)) }
    }
    func pin(_ item: Conversation) {
        update(item) { $0.pinned = !($0.pinned ?? false) }
    }
    private func update(_ item: Conversation, edit: (inout Conversation) -> Void) {
        guard !locked, pending == nil, let i = chats.firstIndex(where:{ $0.id == item.id }) else { return }
        edit(&chats[i])
        if current.id == item.id { current = chats[i] }
        flush()
    }
    func trash(_ item: Conversation) {
        if current.id == item.id { select() }
        update(item) { $0.removed = !($0.removed ?? false) }
    }
    func erase(_ item: Conversation) {
        guard !locked, pending == nil, item.removed == true else { return }
        chats.removeAll { $0.id == item.id && $0.removed == true }
        drafts[item.id] = nil
        flush()
    }
    func branch(before answer: Line) {
        guard !locked, pending == nil,
              let index = current.messages.firstIndex(where:{ $0.id == answer.id }), index > 0 else { return }
        let question = current.messages[index-1]
        var copy = Conversation(messages:Array(current.messages.prefix(index-1)))
        copy.name = "分支 · " + String(current.title.prefix(48))
        copy.updated = Date()
        chats.insert(copy,at:0)
        drafts[copy.id] = question.content
        select(copy)
    }

    private func historyFile() throws -> URL {
        var dir = URL.applicationSupportDirectory.appending(path:"Porta",directoryHint:.isDirectory)
        try FileManager.default.createDirectory(at:dir,withIntermediateDirectories:true)
        var attributes = URLResourceValues()
        attributes.isExcludedFromBackup = true
        try dir.setResourceValues(attributes)
        return dir.appending(path:"messages.json")
    }

    init() {
        do {
            let file = try historyFile()
            if FileManager.default.fileExists(atPath:file.path) {
                let data = try Data(contentsOf:file)
                if let library = try? JSONDecoder().decode(Library.self,from:data) {
                    counts = library.counts ?? [:]
                    chats = library.chats
                    drafts = library.drafts
                    empty = library.blank
                    current = chats.first { $0.id == library.selected && $0.removed != true } ?? empty
                    draft = drafts[current.id] ?? ""
                } else {
                    chats = try JSONDecoder().decode([Conversation].self,from:data)
                    current = chats.first ?? empty
                }
            } else {
                // 安装容器不存在时，避免自动沿用上次卸载遗留的凭据。
                try Service.clear()
                current = empty
                try persist()
            }
            service = try Service.read()
        } catch {
            locked = true
            error = "无法读取本机数据，请解锁设备后重新打开。"
        }
    }

    private func persist() throws {
        delayed?.cancel()
        remember()
        let data = try JSONEncoder().encode(snapshot())
        if official {
            guard let bytes = try AES.GCM.seal(data,using:encryptionKey(service.key)).combined else {
                throw CocoaError(.fileWriteUnknown)
            }
            try bytes.write(to:privateFile(service.key),options:[.atomic,.completeFileProtection])
        } else {
            try data.write(to:historyFile(),options:[.atomic,.completeFileProtection])
        }
    }

    func select(_ chat: Conversation? = nil, hit: UUID? = nil) {
        guard pending == nil, !locked, chat?.removed != true else { return }
        remember()
        interrupted = ""
        searchLine = hit
        current = chat ?? empty
        draft = drafts[current.id] ?? ""
        error = ""
        flush()
    }

    func clear() throws {
        guard pending == nil, !locked else { return }
        guard !official else { throw CocoaError(.fileWriteNoPermission) }
        try clearHistory()
        let dir = try historyFile().deletingLastPathComponent()
        for file in try FileManager.default.contentsOfDirectory(at:dir,includingPropertiesForKeys:nil)
            where file.lastPathComponent.hasPrefix("official-") && file.pathExtension == "bin" {
            try FileManager.default.removeItem(at:file)
        }
        try Service.clear()
        service = Service()
    }

    func clearHistory() throws {
        guard pending == nil, !locked else { throw CocoaError(.fileWriteNoPermission) }
        chats.removeAll()
        counts.removeAll()
        interrupted = ""
        searchLine = nil
        drafts.removeAll()
        empty = Conversation()
        current = empty
        draft = ""
        error = ""
        try persist()
    }

    func save(_ next: Service) throws {
        guard !locked, pending == nil else { throw CocoaError(.fileWriteNoPermission) }
        guard !official else { throw CocoaError(.fileWriteNoPermission) }
        guard !requiresCleanup(for:next) else { throw CocoaError(.fileWriteFileExists) }
        _ = try next.endpoint()
        // 用户可能刚刚手动删空了草稿，先确保磁盘也已更新，再切换钥匙串。
        if next.key != service.key || next.base != service.base {
            let previous = counts
            counts = [:]
            do {
                try persist()
                try next.write()
            } catch {
                counts = previous
                try? persist()
                throw error
            }
        } else {
            try next.write()
        }
        service = next
    }

    func stop() {
        task?.cancel()
        task = nil
        pending = nil
        thought = nil
        interrupted = partial
        partial = ""
        error = "已停止等待，服务仍可能计费。"
    }

    func send(stream: Bool) {
        let text = draft.trimmingCharacters(in:.whitespacesAndNewlines)
        guard pending == nil, !locked, !text.isEmpty else { return }
        guard text.count <= 8000 else { error = "消息请控制在 8000 字以内。"; return }
        let question = Line(role:"user",content:text)
        flush()
        partial = ""
        interrupted = ""
        searchLine = nil
        replyID = UUID()
        sentAt = ProcessInfo.processInfo.systemUptime
        thought = nil
        pending = question
        error = ""
        task = Task {
            defer {
                if pending?.id == question.id { pending = nil; partial = ""; thought = nil; task = nil }
            }
            do {
                let (reply,note) = try await Reply.ask(service,previous:current.messages,draft:text,stream:stream) { [weak self] value, notes in
                    guard let self, self.pending?.id == question.id else { return }
                    if self.thought != notes { self.thought = notes }
                    if self.partial != value { self.partial = value }
                }
                guard !Task.isCancelled, pending?.id == question.id else { return }
                if official { report = nil }
                else {
                    counts[Official.day(),default:0] += 1
                    counts = counts.filter { $0.key >= Official.day(-89) }
                }
                current.updated = Date()
                current.messages += [question,Line(id:replyID,role:"assistant",content:reply,thought:note)]
                if current.id == empty.id { empty = Conversation() }
                chats.removeAll { $0.id == current.id }
                chats.insert(current,at:0)
                draft = ""
                drafts.removeValue(forKey:current.id)
                do { try persist() } catch { self.error = "本次对话未保存，请检查本机存储。" }
            } catch {
                if !Task.isCancelled, pending?.id == question.id {
                    if official, case Official.Failure.denied = error {
                        leave()
                        self.error = "授权已失效，已返回本机空间。"
                        return
                    }
                    interrupted = partial
                    self.error = "请求失败，已保留草稿。请核对模型、网络和用量。"
                }
            }
        }
    }
}
