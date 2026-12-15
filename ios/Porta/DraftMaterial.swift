import Foundation

struct DraftMaterial {
    enum Issue: Error { case invalid, tooLarge, empty, unavailable }
    static let maxFile = 4_194_304
    static let maxText = 1_048_576
    let pages: [String]

    init(text: String) throws {
        guard text.utf16.count <= Self.maxText else { throw Issue.tooLarge }
        guard !text.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty else { throw Issue.empty }
        var normalized = text.replacingOccurrences(of:"\r\n",with:"\n").replacingOccurrences(of:"\r",with:"\n")
        if normalized.hasPrefix("\u{feff}") { normalized.removeFirst() }
        let units = Array(normalized.utf16)
        guard !units.isEmpty, !units.contains(where:{ $0 < 32 && $0 != 9 && $0 != 10 }) else { throw Issue.invalid }
        var pieces: [String] = []
        var start = 0
        while start < units.count {
            var end = min(start + 6000,units.count)
            if end < units.count {
                if let newline = units[(start+2999)..<end].lastIndex(of:10) { end = newline+1 }
                else if (0xdc00...0xdfff).contains(units[end]) { end -= 1 }
            }
            pieces.append(String(decoding:units[start..<end],as:UTF16.self))
            start = end
        }
        pages = pieces
    }

    static func decode(_ data: Data) throws -> String {
        let encoding: String.Encoding
        if data.starts(with:[0xff,0xfe]) { encoding = .utf16LittleEndian }
        else if data.starts(with:[0xfe,0xff]) { encoding = .utf16BigEndian }
        else { encoding = .utf8 }
        guard let text = String(data:data,encoding:encoding) else { throw Issue.invalid }
        return text
    }

    static func read(_ url: URL) throws -> DraftMaterial {
        let access = url.startAccessingSecurityScopedResource()
        defer { if access { url.stopAccessingSecurityScopedResource() } }
        let file = try FileHandle(forReadingFrom:url)
        defer { try? file.close() }
        guard let data = try file.read(upToCount:maxFile+1), data.count <= maxFile else { throw Issue.tooLarge }
        if data.starts(with:[80,75,3,4]) { return try DraftMaterial(text:WordText.extract(data)) }
        return try DraftMaterial(text:decode(data))
    }
}
