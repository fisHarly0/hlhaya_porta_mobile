import Foundation
import Security
import SwiftUI

struct Line: Identifiable, Codable {
    var id = UUID()
    let role: String
    let content: String
}

struct Conversation: Identifiable, Codable {
    var id = UUID()
    var messages: [Line] = []
    var title: String { messages.first?.content ?? "新对话" }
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

private final class NoRedirect: NSObject, URLSessionTaskDelegate {
    func urlSession(_ session: URLSession, task: URLSessionTask,
                    willPerformHTTPRedirection response: HTTPURLResponse, newRequest request: URLRequest,
                    completionHandler: @escaping (URLRequest?) -> Void) {
        completionHandler(nil)
    }
}

private struct Reply: Decodable {
    struct Choice: Decodable {
        struct Text: Decodable { let content: String }
        let message: Text
    }
    let choices: [Choice]

    static func ask(_ service: Service, previous: [Line], draft: String) async throws -> String {
        var request = URLRequest(url:try service.endpoint(),timeoutInterval:90)
        request.httpMethod = "POST"
        request.setValue("Bearer " + service.key,forHTTPHeaderField:"Authorization")
        request.setValue("application/json",forHTTPHeaderField:"Content-Type")
        var messages = previous.suffix(20).map { ["role":$0.role,"content":$0.content] }
        messages.append(["role":"user","content":draft])
        request.httpBody = try JSONSerialization.data(withJSONObject:[
            "model":service.model,"stream":false,"messages":messages
        ])
        let config = URLSessionConfiguration.ephemeral
        config.httpShouldSetCookies = false
        config.urlCache = nil
        let session = URLSession(configuration:config,delegate:NoRedirect(),delegateQueue:nil)
        defer { session.invalidateAndCancel() }
        let (bytes,response) = try await session.bytes(for:request)
        guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode)
            else { throw URLError(.badServerResponse) }
        var data = Data()
        for try await byte in bytes {
            guard data.count < 2_097_152 else { throw URLError(.dataLengthExceedsMaximum) }
            data.append(byte)
        }
        guard let value = try JSONDecoder().decode(Reply.self,from:data).choices.first?.message.content,
              !value.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty, value.count <= 64000
            else { throw URLError(.cannotDecodeContentData) }
        return value
    }
}

@MainActor final class ChatStore: ObservableObject {
    @Published var service = Service()
    @Published var chats: [Conversation] = []
    @Published var current = Conversation()
    @Published var draft = ""
    @Published var error = ""
    @Published var pending: Line?
    @Published var locked = false
    private var task: Task<Void,Never>?
    private var drafts: [UUID:String] = [:]
    private var empty = Conversation()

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
                chats = try JSONDecoder().decode([Conversation].self,from:Data(contentsOf:file))
            } else {
                // 安装容器不存在时，避免自动沿用上次卸载遗留的凭据。
                try Service.clear()
                try persist()
            }
            service = try Service.read()
            current = chats.first ?? empty
        } catch {
            locked = true
            error = "无法读取本机数据，请解锁设备后重新打开。"
        }
    }

    private func persist() throws {
        try JSONEncoder().encode(chats).write(to:historyFile(),options:[.atomic,.completeFileProtection])
    }

    func select(_ chat: Conversation? = nil) {
        guard pending == nil else { return }
        drafts[current.id] = draft
        current = chat ?? empty
        draft = drafts[current.id] ?? ""
        error = ""
    }

    func clear() throws {
        guard pending == nil, !locked else { return }
        try Service.clear()
        service = Service()
        chats.removeAll()
        drafts.removeAll()
        empty = Conversation()
        current = empty
        draft = ""
        error = ""
        try persist()
    }

    func save(_ next: Service) throws {
        guard !locked, pending == nil else { throw CocoaError(.fileWriteNoPermission) }
        let different = next.key != service.key || next.base != service.base
        if different && !chats.isEmpty { throw CocoaError(.fileWriteFileExists) }
        try next.write()
        if different && !service.key.isEmpty { draft = ""; drafts.removeAll() }
        service = next
    }

    func stop() {
        task?.cancel()
        task = nil
        pending = nil
        error = "已停止等待，服务仍可能计费。"
    }

    func send() {
        let text = draft.trimmingCharacters(in:.whitespacesAndNewlines)
        guard pending == nil, !locked, !text.isEmpty else { return }
        guard text.count <= 8000 else { error = "消息请控制在 8000 字以内。"; return }
        let question = Line(role:"user",content:text)
        pending = question
        error = ""
        task = Task {
            defer {
                if pending?.id == question.id { pending = nil; task = nil }
            }
            do {
                let reply = try await Reply.ask(service,previous:current.messages,draft:text)
                guard !Task.isCancelled, pending?.id == question.id else { return }
                current.messages += [question,Line(role:"assistant",content:reply)]
                if current.id == empty.id { empty = Conversation() }
                chats.removeAll { $0.id == current.id }
                chats.insert(current,at:0)
                draft = ""
                drafts.removeValue(forKey:current.id)
                do { try persist() } catch { self.error = "本次对话未保存，请检查本机存储。" }
            } catch {
                if !Task.isCancelled { self.error = "请求失败，已保留草稿。请核对模型、网络和用量。" }
            }
        }
    }
}
