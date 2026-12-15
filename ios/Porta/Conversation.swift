import Foundation

struct Line: Identifiable, Codable, Equatable {
    var id = UUID()
    let role: String
    let content: String
    var thought: Thought? = nil
    var otherAnswers: [SavedAnswer]?
    var answerIndex: Int?
}

struct ChatLibrary: Codable {
    var chats: [Conversation]
    var drafts: [UUID:String]
    var blank: Conversation
    var selected: UUID
    var counts: [String:Int]? = nil
    var activity: RequestLog? = nil
}

struct Conversation: Identifiable, Codable {
    var id = UUID()
    var messages: [Line] = []
    var name: String?
    var updated: Date?
    var pinned: Bool?
    var removed: Bool?, archived: Bool?
    var extendedContext: Bool?
    var title: String {
        if let name, !name.isEmpty { return name }
        return messages.first?.content ?? "新对话"
    }
}

/// 只取连续完整轮次。bytes 是正文 UTF-8 大小加每条固定余量，不是 token 计费值。
struct ChatContext {
    static let normal = 10, extended = 64, textBytes = 98304, overhead = 32
    let first: Int
    let end: Int
    let bytes: Int
    var turns: Int { (end - first) / 2 }
    var omitted: Int { first / 2 }

    init(_ history: [Line], before end: Int, prompt: String, extended: Bool) throws {
        guard (0...history.count).contains(end), end.isMultiple(of:2) else { throw CocoaError(.fileReadCorruptFile) }
        let limit = extended ? Self.extended : Self.normal
        var used = prompt.utf8.count + Self.overhead
        var start = end
        while start >= 2 && end - start < limit * 2 {
            let q = history[start-2], a = history[start-1]
            guard q.role == "user", a.role == "assistant",
                  !q.content.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty,
                  !a.content.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty else { break }
            let pair = q.content.utf8.count + a.content.utf8.count + 2 * Self.overhead
            guard pair <= Self.textBytes - used else { break }
            used += pair
            start -= 2
        }
        self.first = start
        self.end = end
        self.bytes = used
    }
}

struct Thought: Codable, Equatable {
    let summary: Bool
    let text: String
    var title: String { summary ? "思考摘要" : "思考过程" }
}
