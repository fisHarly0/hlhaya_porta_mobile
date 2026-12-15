import Foundation
import Compression

/// 只读取 DOCX 正文，不展开目录、不跟随关系、不加载图片、宏或外部实体。
enum WordText {
    private static let entryName = Data("word/document.xml".utf8)
    private struct Directory {
        let bytes: Data
        func number(_ offset: Int,_ count: Int = 2) throws -> Int {
            guard offset >= 0, offset+count <= bytes.count else { throw DraftMaterial.Issue.invalid }
            var value = 0
            for i in 0..<count { value |= Int(bytes[offset+i]) << (i*8) }
            return value
        }
        func document() throws -> Data {
            guard bytes.count >= 22 else { throw DraftMaterial.Issue.invalid }
            var end = bytes.count-22
            let floor = max(0,end-65535)
            while end >= floor {
                if try number(end,4) == 0x06054b50, try number(end+20) == bytes.count-end-22 { break }
                end -= 1
            }
            guard end >= floor, try number(end+4,4) == 0 else { throw DraftMaterial.Issue.invalid }
            let count = try number(end+10)
            var pos = try number(end+16,4)
            guard count <= 256, try number(end+8) == count,
                  try number(end+12,4) + pos == end else { throw DraftMaterial.Issue.invalid }
            let directory = pos
            var budget = 8*1024*1024
            var result: Data?
            for _ in 0..<count {
                guard try number(pos,4) == 0x02014b50 else { throw DraftMaterial.Issue.invalid }
                let size = try number(pos+24,4)
                let nameLength = try number(pos+28)
                let name = pos+46
                let next = try name+nameLength+number(pos+30)+number(pos+32)
                budget -= size
                guard next <= end, budget >= 0 else { throw DraftMaterial.Issue.tooLarge }
                if bytes[name..<(name+nameLength)].elementsEqual(WordText.entryName) {
                    let local = try number(pos+42,4)
                    let method = try number(pos+10)
                    let packed = try number(pos+20,4)
                    let start = try local+30+number(local+26)+number(local+28)
                    guard result == nil, size > 0, size <= DraftMaterial.maxFile, packed > 0,
                          start+packed <= directory, try number(pos+8) & 1 == 0,
                          try number(local,4) == 0x04034b50, try number(local+8) == method,
                          try number(local+26) == nameLength,
                          bytes[(local+30)..<(local+30+nameLength)].elementsEqual(WordText.entryName)
                    else { throw DraftMaterial.Issue.invalid }
                    let compressed = bytes.subdata(in:start..<(start+packed))
                    let xml: Data
                    if method == 0, packed == size { xml = compressed }
                    else if method == 8 {
                        var buffer = [UInt8](repeating:0,count:size+1)
                        let decoded = compressed.withUnsafeBytes { (input: UnsafeRawBufferPointer) -> Int in
                            guard let source = input.bindMemory(to:UInt8.self).baseAddress else { return 0 }
                            return compression_decode_buffer(&buffer,size+1,source,packed,nil,COMPRESSION_ZLIB)
                        }
                        guard decoded == size else { throw DraftMaterial.Issue.invalid }
                        xml = Data(buffer.prefix(size))
                    } else { throw DraftMaterial.Issue.invalid }
                    guard WordText.crc(xml) == (try number(pos+16,4)) else { throw DraftMaterial.Issue.invalid }
                    result = xml
                }
                pos = next
            }
            guard pos == end, let result else { throw DraftMaterial.Issue.invalid }
            return result
        }
    }

    private static let table: [UInt32] = (0..<256).map { n in
        var c = UInt32(n)
        for _ in 0..<8 { c = (c >> 1) ^ ((c & 1) == 0 ? 0 : 0xedb88320) }
        return c
    }
    private static func crc(_ data: Data) -> Int {
        var c = UInt32.max
        for b in data { c = table[Int((c ^ UInt32(b)) & 255)] ^ (c >> 8) }
        return Int(~c)
    }

    static func extract(_ data: Data) throws -> String {
        let source = try Directory(bytes:data).document()
        let text = try DraftMaterial.decode(source)
        guard !text.contains("<!DOCTYPE"), !text.contains("<!ENTITY"), !text.contains("\0")
        else { throw DraftMaterial.Issue.invalid }
        let parser = XMLParser(data:source)
        let sink = Paragraphs()
        parser.shouldProcessNamespaces = true
        parser.shouldResolveExternalEntities = false
        parser.externalEntityResolvingPolicy = .never
        parser.delegate = sink
        guard parser.parse(), !sink.invalid else { throw DraftMaterial.Issue.invalid }
        return sink.value
    }

    private final class Paragraphs: NSObject, XMLParserDelegate {
        var value = ""
        var invalid = false
        private var depth = 0, run = 0, hidden = 0, length = 0
        private func word(_ uri: String?) -> Bool {
            uri == "http://schemas.openxmlformats.org/wordprocessingml/2006/main" ||
                uri == "http://purl.oclc.org/ooxml/wordprocessingml/main"
        }
        private func add(_ part: String,_ parser: XMLParser) {
            length += part.utf16.count
            if length > DraftMaterial.maxText { invalid = true; parser.abortParsing(); return }
            value += part
        }
        func parser(_ parser: XMLParser,didStartElement name: String,namespaceURI uri: String?,
                    qualifiedName: String?,attributes: [String:String]) {
            depth += 1
            if depth > 96 { invalid = true; parser.abortParsing(); return }
            guard word(uri) else { return }
            if name == "del" { hidden += 1 }
            guard hidden == 0 else { return }
            if name == "t" { run = depth }
            if name == "br" || name == "cr" { add("\n",parser) }
            if name == "tab" { add("\t",parser) }
        }
        func parser(_ parser: XMLParser,foundCharacters string: String) {
            if depth == run && hidden == 0 { add(string,parser) }
        }
        func parser(_ parser: XMLParser,didEndElement name: String,namespaceURI uri: String?,qualifiedName: String?) {
            if word(uri) {
                if name == "del" { hidden -= 1 }
                if name == "p" && hidden == 0 { add("\n",parser) }
            }
            if run == depth { run = 0 }
            depth -= 1
        }
    }
}
