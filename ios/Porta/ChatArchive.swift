import Foundation
import CryptoKit

struct ArchivePlan {
    let id: UUID
    let scope: String
    let before: [UUID]
    let additions: [Conversation]
}

/// 普通备份保留当前文字。仅显式选择全部版本时加密保存其他候选。
enum ChatArchive {
    private static let magic = Data("PORTA1".utf8)
    private static let full = Data("PORTA2".utf8)
    private static let limit = 4_194_304
    enum Issue: Error { case invalid, wrongSpace, full, empty }
    private struct Archive: Codable {
        let scope: String
        let chats: [Entry]
    }
    private struct Versions: Codable, Hashable {
        let selected: Int
        let others: [String]
        init(_ message: Line) {
            selected = message.answerIndex ?? 0
            others = message.otherAnswers?.map(\.content) ?? []
        }
        func validate() throws {
            guard others.count < 20, (0...others.count).contains(selected) else { throw Issue.invalid }
            for value in others {
                guard value.utf16.count <= 128_000, !value.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty
                else { throw Issue.invalid }
            }
        }
    }
    private struct Identity: Hashable {
        let lines: [String]
        let title: String?
        let versions: [Versions]?
    }
    private struct Entry: Codable {
        let title: String
        let pin: Bool
        let archived: Bool
        let time: Int64
        let lines: [String]
        let versions: [Versions]?
        var identity: Identity {
            Identity(lines:lines,title:versions == nil ? nil : title,versions:versions)
        }
        init(_ chat: Conversation,allVersions: Bool) {
            title = chat.name ?? ""
            pin = chat.pinned == true
            archived = chat.archived == true
            time = Int64((chat.updated?.timeIntervalSince1970 ?? 0)*1000)
            lines = chat.messages.map(\.content)
            versions = allVersions ? chat.messages.filter { $0.role == "assistant" }.map(Versions.init) : nil
        }
        func validate(allVersions: Bool) throws {
            guard allVersions == (versions != nil) else { throw Issue.invalid }
            if let versions {
                guard versions.count == lines.count/2 else { throw Issue.invalid }
                for answer in versions { try answer.validate() }
            }
            guard title.utf16.count <= 1024, (0...253402300799999).contains(time),
                  (2...800).contains(lines.count), lines.count.isMultiple(of:2) else { throw Issue.invalid }
            for (n,line) in lines.enumerated() {
                guard line.utf16.count <= (n.isMultiple(of:2) ? 16_100 : 128_000),
                      !line.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty else { throw Issue.invalid }
            }
        }
    }
    static func scope(_ service: Service,_ official: Bool) throws -> String {
        _ = try service.endpoint()
        var base = service.base
        while base.hasSuffix("/") { base.removeLast() }
        if !base.hasSuffix("/v1") { base += "/v1" }
        let id = (official ? "official" : "local") + "\n" + base + "\n" + service.key
        return Data(SHA256.hash(data:Data(id.utf8))).base64EncodedString()
    }
    static func export(_ chats: [Conversation],scope: String,allVersions: Bool = false) throws -> (Data,String) {
        let header = allVersions ? full : magic
        var entries: [Entry] = []
        var payloadBytes = 0
        var count = 0
        for chat in chats where chat.removed != true && !chat.messages.isEmpty {
            count += chat.messages.count
            guard count <= 20_000, entries.count < 100 else { throw Issue.full }
            for (i,line) in chat.messages.enumerated() {
                guard line.role == (i.isMultiple(of:2) ? "user" : "assistant") else { throw Issue.invalid }
                payloadBytes += line.content.utf8.count
                if allVersions {
                    for value in line.otherAnswers ?? [] { payloadBytes += value.content.utf8.count }
                }
                guard payloadBytes <= limit else { throw Issue.full }
            }
            let row = Entry(chat,allVersions:allVersions)
            try row.validate(allVersions:allVersions)
            entries.append(row)
        }
        guard !entries.isEmpty else { throw Issue.empty }
        let encoder = JSONEncoder()
        encoder.outputFormatting = .withoutEscapingSlashes
        let clear = try encoder.encode(Archive(scope:scope,chats:entries))
        guard clear.count <= limit - 34 else { throw Issue.full }
        let key = SymmetricKey(size:.bits256)
        guard let bytes = try AES.GCM.seal(clear,using:key,authenticating:header).combined else { throw Issue.invalid }
        return (header + bytes,key.withUnsafeBytes { Data($0).base64EncodedString() })
    }
    static func read(_ url: URL) throws -> Data {
        let access = url.startAccessingSecurityScopedResource()
        defer { if access { url.stopAccessingSecurityScopedResource() } }
        let file = try FileHandle(forReadingFrom:url)
        defer { try? file.close() }
        guard let data = try file.read(upToCount:limit+1), data.count <= limit, data.starts(with:magic) || data.starts(with:full)
        else { throw Issue.invalid }
        return data
    }
    static func restore(_ bytes: Data,code: String,scope: String,id: UUID,existing: [Conversation]) throws -> ArchivePlan {
        let allVersions = bytes.starts(with:full)
        let header = allVersions ? full : magic
        guard bytes.count > 34, bytes.count <= limit, bytes.starts(with:header), code.utf8.count == 44,
              let raw = Data(base64Encoded:code), raw.count == 32, raw.base64EncodedString() == code
        else { throw Issue.invalid }
        let box = try AES.GCM.SealedBox(combined:Data(bytes.dropFirst(header.count)))
        let data = try AES.GCM.open(box,using:SymmetricKey(data:raw),authenticating:header)
        let archive = try JSONDecoder().decode(Archive.self,from:data)
        guard archive.scope == scope else { throw Issue.wrongSpace }
        guard (1...100).contains(archive.chats.count) else { throw Issue.invalid }
        var known: [Identity:Int] = [:]
        for chat in existing {
            known[Entry(chat,allVersions:allVersions).identity,default:0] += 1
        }
        var additions: [Conversation] = []
        var count = 0
        for row in archive.chats {
            try row.validate(allVersions:allVersions)
            count += row.lines.count
            guard count <= 20_000 else { throw Issue.full }
            let key = row.identity
            if let copies = known[key], copies > 0 {
                if allVersions { known[key] = copies - 1 }
                continue
            }
            if !allVersions { known[key] = 1 }
            guard additions.count + existing.count < 100 else { throw Issue.full }
            let messages = row.lines.enumerated().map { n,line in
                var message = Line(role:n.isMultiple(of:2) ? "user" : "assistant",content:line)
                if !n.isMultiple(of:2), let versions = row.versions, !versions[n/2].others.isEmpty {
                    message.answerIndex = versions[n/2].selected
                    message.otherAnswers = versions[n/2].others.map { SavedAnswer(content:$0,thought:nil) }
                }
                return message
            }
            var chat = Conversation(messages:messages)
            chat.name = row.title
            chat.pinned = row.pin
            chat.archived = row.archived
            chat.updated = Date(timeIntervalSince1970:Double(row.time)/1000)
            additions.append(chat)
        }
        return ArchivePlan(id:id,scope:scope,before:existing.map(\.id),additions:additions)
    }
}
