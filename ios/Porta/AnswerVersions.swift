import Foundation

struct SavedAnswer: Codable, Equatable {
    let content: String
    let thought: Thought?
    var length: Int { content.utf16.count + (thought?.text.utf16.count ?? 0) }
}

struct AnswerVersions {
    enum Issue: Error { case invalid, stale, full, temporaryBranch, needsPhoto, limit }
    let original: Line
    let space: UUID
    let question: String
    let selected: Int
    let answers: [SavedAnswer]
    let forks: Bool
    private let chat: UUID
    private let line: Int
    private let count: Int

    init(_ current: Conversation,id: UUID,space: UUID) throws {
        let rows = current.messages
        guard current.removed != true, let i = rows.firstIndex(where:{ $0.id == id }),
              rows.count.isMultiple(of:2), !i.isMultiple(of:2), rows[i].role == "assistant",
              rows[i-1].role == "user" else { throw Issue.invalid }
        let row = rows[i]
        var list = row.otherAnswers ?? []
        let pick = row.answerIndex ?? 0
        guard list.count < 20, (0...list.count).contains(pick) else { throw Issue.invalid }
        list.insert(SavedAnswer(content:row.content,thought:row.thought),at:pick)
        self.space = space
        chat = current.id
        count = rows.count
        line = i
        question = rows[i-1].content
        original = row
        forks = i != rows.count-1
        selected = pick
        answers = list
    }

    func validate(_ current: Conversation,space: UUID,temporary: Bool,count: Int) throws {
        guard self.space == space, current.id == chat, current.removed != true,
              current.messages.count == self.count, current.messages[line] == original,
              current.messages[line-1].content == question else { throw Issue.stale }
        if forks && temporary { throw Issue.temporaryBranch }
        if forks && count >= 100 { throw Issue.full }
    }

    func context(_ current: Conversation) throws -> [Line] {
        guard !question.hasPrefix("[图片] ") else { throw Issue.needsPhoto }
        guard answers.count < 20 else { throw Issue.limit }
        let prefix = current.messages.prefix(line-1)
        var extra = answers.reduce(0) { $0 + $1.length }
        for row in prefix {
            for old in row.otherAnswers ?? [] { extra += old.length }
        }
        guard extra <= 524288 else { throw Issue.limit }
        let window = try ChatContext(current.messages,before:line-1,prompt:question,extended:current.extendedContext == true)
        return Array(current.messages[window.first..<window.end])
    }

    func applying(to current: Conversation,chosen: Int,added: SavedAnswer?) throws -> Conversation {
        var list = answers
        if let added { list.append(added) }
        guard list.indices.contains(chosen), list.count <= 20 else { throw Issue.invalid }
        let answer = list.remove(at:chosen)
        var updated = Line(id:original.id,role:"assistant",content:answer.content,thought:answer.thought)
        updated.otherAnswers = list
        updated.answerIndex = chosen
        var result = current
        if forks {
            result = Conversation(messages:Array(current.messages.prefix(line+1)))
            result.name = "分支 · " + String(current.title.prefix(48))
        }
        result.messages[line] = updated
        result.updated = Date()
        return result
    }
}
