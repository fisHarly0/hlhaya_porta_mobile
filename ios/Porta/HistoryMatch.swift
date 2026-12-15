import Foundation

/// The same message can appear in a branch. Include its conversation in the row ID.
struct HistoryMatch: Identifiable {
    let chat: Conversation
    let line: UUID?
    let preview: String
    var id: String { chat.id.uuidString + "/" + (line?.uuidString ?? "chat") }

    static func snippet(_ text: String, near hit: String.Index? = nil) -> String {
        let anchor = hit ?? text.startIndex
        let start = text.index(anchor,offsetBy:-8,limitedBy:text.startIndex) ?? text.startIndex
        return (start == text.startIndex ? "" : "…") + String(text[start...].prefix(72))
            .replacingOccurrences(of:"\n",with:" ").replacingOccurrences(of:"\r",with:" ")
    }

    static func rows(_ chats: [Conversation], query: String, bin: Bool, archived: Bool,
                     limit: Int, draft: (Conversation) -> String) -> [HistoryMatch] {
        var results = [HistoryMatch]()
        for item in chats where (item.removed == true) == bin {
            if results.count >= limit { break }
            let hidden = item.archived == true
            if !bin && (archived || query.isEmpty) && hidden != archived { continue }
            let prefix = hidden && !archived ? "已归档 · " : ""
            let unsent = draft(item)
            if query.isEmpty {
                let latest = unsent.isEmpty ? snippet(item.messages.last?.content ?? "") : "草稿 · " + snippet(unsent)
                results.append(HistoryMatch(chat:item,line:nil,preview:prefix + latest))
                continue
            }
            let before = results.count
            if let match = unsent.range(of:query,options:.caseInsensitive) {
                results.append(HistoryMatch(chat:item,line:nil,preview:prefix + "草稿 · " + snippet(unsent,near:match.lowerBound)))
            }
            for index in item.messages.indices.reversed() {
                if results.count >= limit { break }
                let line = item.messages[index]
                guard let match = line.content.range(of:query,options:.caseInsensitive) else { continue }
                let label = "第 \(index/2+1) 轮" + (line.role == "user" ? "提问" : "回复")
                let text = snippet(line.content,near:match.lowerBound)
                results.append(HistoryMatch(chat:item,line:line.id,preview:prefix + label + " · " + text))
            }
            if results.count == before && item.title.range(of:query,options:.caseInsensitive) != nil {
                results.append(HistoryMatch(chat:item,line:nil,preview:prefix + snippet(item.messages.first?.content ?? "")))
            }
        }
        return results
    }
}
