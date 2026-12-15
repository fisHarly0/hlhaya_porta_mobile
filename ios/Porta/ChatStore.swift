import Foundation
import CryptoKit
import SwiftUI

@MainActor final class ChatStore: ObservableObject {
    @Published var service = Service()
    @Published var chats: [Conversation] = []
    @Published var current = Conversation()
    @Published var draft = "" { didSet { schedule() } }
    @Published var error = ""
    @Published var pending: Line?
    @Published private(set) var regenerating: UUID?
    let inputs = DraftInputs()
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
    @Published private var ordinary: Library?
    @Published var picture: ChatPicture?
    @Published var loadingPhoto: UUID?
    var temporary: Bool { ordinary != nil }
    private var counts: [String:Int] = [:]
    func toggleTemporary() {
        guard pending == nil, !locked else { return }
        if let prior = ordinary {
            ordinary = nil
            restore(prior)
        } else {
            do { try persist() } catch { self.error = "未能保存当前草稿，请检查本机存储。"; return }
            ordinary = snapshot()
            let blank = Conversation()
            restore(Library(chats:[],drafts:[:],blank:blank,selected:blank.id))
        }
    }
    func discardPhoto() { picture = nil; loadingPhoto = nil }
    func importTicket() throws -> DraftTicket {
        guard !locked, pending == nil else { throw CancellationError() }
        return inputs.begin(space:spaceID,chat:current.id)
    }
    func appendExcerpt(_ preview: DraftPreview,page: Int,range: NSRange? = nil) throws {
        guard !locked, pending == nil, inputs.contains(preview.ticket,space:spaceID,chat:current.id)
        else { throw CancellationError() }
        draft = try preview.appending(to:draft,page:page,range:range)
        inputs.cancel()
    }
    func appendBackup(_ plan: ArchivePlan) throws {
        guard pending == nil, !locked, !temporary, plan.id == spaceID,
              plan.scope == (try ChatArchive.scope(service,official)), chats.count + plan.additions.count <= 100,
              chats.map(\.id) == plan.before else { throw CancellationError() }
        let old = chats
        chats += plan.additions
        do { try persist() } catch { chats = old; throw error }
    }
    private var suspended: (Service, Library)?
    var official: Bool { suspended != nil }
    var localDays: [UsagePoint] {
        counts.map { UsagePoint(date:$0.key, requests:$0.value) }
    }
    private func snapshot() -> Library {
        Library(chats:chats,drafts:drafts,blank:empty,selected:current.id,counts:counts,activity:activity)
    }
    private func restore(_ library: Library) {
        delayed?.cancel()
        inputs.cancel()
        regenerating = nil
        discardPhoto()
        chats = library.chats
        drafts = library.drafts
        counts = library.counts ?? [:]
        activity = library.activity ?? RequestLog()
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
        guard !temporary, scope == spaceID, pending == nil, !locked, let first = models.first else { throw CancellationError() }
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
        finishAttempt(.cancelled)
        let saved = (try? persist()) != nil
        ordinary = nil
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
    private typealias Library = ChatLibrary
    @Published private var activity = RequestLog()
    var requestDays: [String:RequestLog.Day] {
        let start = Official.day(-89), end = Official.day()
        return activity.days.filter { $0.key >= start && $0.key <= end }
    }
    private func finishAttempt(_ outcome: RequestLog.Outcome) {
        guard activity.finish(outcome,day:Official.day(),since:Official.day(-89)) else { return }
        if official { report = nil }
        if outcome != .completed { flush() }
    }
    private var delayed: Task<Void,Never>?
    private(set) var sections = StreamingSections()
    @Published var partial = "" { didSet { sections.update(partial) } }
    @Published var interrupted = ""
    @Published var searchLine: UUID?
    private func schedule() {
        delayed?.cancel()
        guard !temporary else { return }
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
    func toggle(_ item: Conversation, _ flag: WritableKeyPath<Conversation,Bool?>) {
        update(item) { $0[keyPath:flag] = !($0[keyPath:flag] ?? false) }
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
        guard !temporary, !locked, pending == nil,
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
                    activity = library.activity ?? RequestLog()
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
        guard !temporary else { return }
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
        guard !temporary, pending == nil, !locked, chat?.removed != true else { return }
        inputs.cancel()
        discardPhoto()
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
        guard !temporary, pending == nil, !locked else { throw CocoaError(.fileWriteNoPermission) }
        inputs.cancel()
        discardPhoto()
        chats.removeAll()
        counts.removeAll()
        activity = RequestLog()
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
        guard !temporary, !locked, pending == nil else { throw CocoaError(.fileWriteNoPermission) }
        guard !official else { throw CocoaError(.fileWriteNoPermission) }
        guard !requiresCleanup(for:next) else { throw CocoaError(.fileWriteFileExists) }
        _ = try next.endpoint()
        // 用户可能刚刚手动删空了草稿，先确保磁盘也已更新，再切换钥匙串。
        if next.key != service.key || next.base != service.base {
            let previous = counts, previousActivity = activity
            counts = [:]
            activity = RequestLog()
            do {
                try persist()
                try next.write()
                inputs.cancel()
                discardPhoto()
            } catch {
                counts = previous
                activity = previousActivity
                try? persist()
                throw error
            }
        } else {
            try next.write()
        }
        service = next
    }

    private func recordReply() {
        finishAttempt(.completed)
        if !official && !temporary {
            counts[Official.day(),default:0] += 1
            counts = counts.filter { $0.key >= Official.day(-89) }
        }
    }
    func contextPreview() throws -> ChatContext {
        try ChatContext(current.messages,before:current.messages.count,
                        prompt:draft.trimmingCharacters(in:.whitespacesAndNewlines),extended:current.extendedContext == true)
    }
    func setExtendedContext(_ enabled: Bool, chat: UUID) throws {
        guard !locked, pending == nil, chat == current.id, let i = chats.firstIndex(where:{ $0.id == chat }) else {
            throw CancellationError()
        }
        let old = current.extendedContext
        current.extendedContext = enabled
        chats[i] = current
        do { try persist() } catch { current.extendedContext = old; chats[i] = current; throw error }
    }
    func answerVersions(_ id: UUID) throws -> AnswerVersions {
        guard !locked, pending == nil, picture == nil, loadingPhoto == nil else { throw CancellationError() }
        return try AnswerVersions(current,id:id,space:spaceID)
    }
    func selectAnswer(_ target: AnswerVersions,index: Int) throws {
        guard !locked, pending == nil, picture == nil, loadingPhoto == nil else { throw CancellationError() }
        if target.selected == index { return }
        try applyAnswer(target,chosen:index,added:nil)
    }
    private func applyAnswer(_ target: AnswerVersions,chosen: Int,added: SavedAnswer?) throws {
        try target.validate(current,space:spaceID,temporary:temporary,count:chats.count)
        let next = try target.applying(to:current,chosen:chosen,added:added)
        inputs.cancel()
        remember()
        if target.forks { draft = "" }
        current = next
        chats.removeAll { $0.id == next.id }
        chats.insert(next,at:0)
        searchLine = next.messages.last?.id
        interrupted = ""
        if added != nil { recordReply() }
        flush()
    }
    func regenerate(_ target: AnswerVersions,stream: Bool) throws {
        guard !locked, pending == nil, picture == nil, loadingPhoto == nil else { throw CancellationError() }
        try target.validate(current,space:spaceID,temporary:temporary,count:chats.count)
        let context = try target.context(current)
        let original = service
        _ = try original.endpoint()
        let question = Line(role:"user",content:target.question)
        let probe = beginReply(question,replacing:target.original.id)
        task = Task {
            defer { if pending?.id == question.id { endReply() } }
            do {
                try Task.checkCancellation()
                let (text,note) = try await Reply.ask(original,previous:context,draft:target.question,
                                                      image:nil,stream:stream,extended:current.extendedContext == true,probe:probe) { [weak self] value, notes in
                    guard let self, self.pending?.id == question.id, self.spaceID == target.space else { return }
                    self.partial = value
                    self.thought = notes
                }
                guard !Task.isCancelled, pending?.id == question.id, target.space == spaceID,
                      service.model == original.model, service.key == original.key, service.base == original.base
                else { return }
                try applyAnswer(target,chosen:target.answers.count,added:SavedAnswer(content:text,thought:note))
            } catch {
                guard !Task.isCancelled, pending?.id == question.id, target.space == spaceID else { return }
                finishAttempt(error is Reply.Incomplete ? .interrupted : .failed)
                if official, case Official.Failure.denied = error {
                    leave()
                    self.error = "授权已失效，已返回本机空间。"
                } else {
                    interrupted = partial
                    let reason = (error as? Reply.Incomplete)?.errorDescription ?? "重新生成失败。"
                    self.error = reason + "原回答与草稿已保留。请核对服务用量。"
                }
            }
        }
    }

    private func beginReply(_ question: Line,replacing: UUID? = nil) -> UsageProbe? {
        inputs.cancel()
        flush()
        pending = question
        regenerating = replacing
        replyID = UUID()
        sentAt = ProcessInfo.processInfo.systemUptime
        partial = ""
        interrupted = ""
        thought = nil
        error = ""
        return activity.begin(temporary:temporary)
    }
    private func endReply() {
        task = nil
        regenerating = nil
        pending = nil
        thought = nil
        partial = ""
    }
    func stop() {
        task?.cancel()
        finishAttempt(.cancelled)
        interrupted = partial
        endReply()
        error = "已停止等待，服务仍可能计费。"
    }

    func send(stream: Bool) {
        let text = draft.trimmingCharacters(in:.whitespacesAndNewlines)
        guard pending == nil, loadingPhoto == nil, !locked, !text.isEmpty else { return }
        guard text.count <= 8000 else { error = "消息请控制在 8000 字以内。"; return }
        let image = picture?.jpeg
        let question = Line(role:"user",content:image == nil ? text : "[图片] " + text)
        searchLine = nil
        let probe = beginReply(question)
        task = Task {
            defer { if pending?.id == question.id { endReply() } }
            do {
                let (reply,note) = try await Reply.ask(service,previous:current.messages,draft:text,image:image,stream:stream,
                                                       extended:current.extendedContext == true,probe:probe) { [weak self] value, notes in
                    guard let self, self.pending?.id == question.id else { return }
                    if self.thought != notes { self.thought = notes }
                    if self.partial != value { self.partial = value }
                }
                guard !Task.isCancelled, pending?.id == question.id else { return }
                discardPhoto()
                recordReply()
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
                    finishAttempt(error is Reply.Incomplete ? .interrupted : .failed)
                    if official, case Official.Failure.denied = error {
                        leave()
                        self.error = "授权已失效，已返回本机空间。"
                        return
                    }
                    interrupted = partial
                    if let reason = error as? Reply.Incomplete {
                        self.error = reason.localizedDescription + "草稿已保留，请核对服务用量。"
                    } else {
                        self.error = image == nil ? "请求失败，已保留草稿。请核对模型、网络和用量。" : "发送失败，图片仍在。请检查模型是否支持图片，或移除后再试。"
                    }
                }
            }
        }
    }
}
