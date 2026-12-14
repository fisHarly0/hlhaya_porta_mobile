import SwiftUI
import UIKit

/// 仅做本地展示，不解析远程图片。复制整条回复仍用原文。
struct RichReply: View, Equatable {
    let source: String

    private enum Piece {
        case text(String)
        case heading(Int,String)
        case quote(String)
        case code(String,String)
        case rule
        case table([[String]])
        case literal(String)
    }
    private static func cells(_ line: String) -> [String] {
        var value = line.trimmingCharacters(in:.whitespaces)
        if value.hasPrefix("|") { value.removeFirst() }
        if value.hasSuffix("|") { value.removeLast() }
        return value.components(separatedBy:"|").map { $0.trimmingCharacters(in:.whitespaces) }
    }
    private static func separator(_ line: String) -> Bool {
        guard line.contains("|"), line.contains("---"), line.utf8.count <= 500 else { return false }
        let parts = cells(line)
        return (2...10).contains(parts.count) && parts.allSatisfy {
            let s = $0.trimmingCharacters(in:CharacterSet(charactersIn:":"))
            return s.count >= 3 && s.allSatisfy { $0 == "-" }
        }
    }
    private static func parse(_ raw: String) -> [Piece] {
        let lines = raw.replacingOccurrences(of:"\r\n",with:"\n").components(separatedBy:"\n")
        var items: [Piece] = []
        var paragraph: [String] = []
        func flush() {
            if !paragraph.isEmpty {
                items.append(.text(paragraph.joined(separator:"\n")))
                paragraph.removeAll(keepingCapacity:true)
            }
        }
        var i = 0
        while i < lines.count {
            if items.count >= 112 {
                flush()
                items.append(.literal(lines[i...].joined(separator:"\n")))
                break
            }
            let text = lines[i].trimmingCharacters(in:.whitespaces)
            i += 1
            if text.isEmpty { flush(); continue }
            if text.hasPrefix("```") || text.hasPrefix("~~~") {
                flush()
                let fence = String(text.prefix { $0 == text.first })
                let language = String(text.dropFirst(fence.count)).trimmingCharacters(in:.whitespaces)
                let start = i
                while i < lines.count {
                    let end = lines[i].trimmingCharacters(in:.whitespaces)
                    if end.hasPrefix(fence) && end.allSatisfy({ $0 == fence.first }) { break }
                    i += 1
                }
                items.append(.code(language,lines[start..<i].joined(separator:"\n")))
                if i < lines.count { i += 1 }
                continue
            }
            if text == "---" || text == "***" || text == "___" {
                flush(); items.append(.rule); continue
            }
            let count = text.prefix { $0 == "#" }.count
            if (1...6).contains(count), text.dropFirst(count).first == " " {
                flush(); items.append(.heading(count,String(text.dropFirst(count+1)))); continue
            }
            if text.hasPrefix(">") {
                flush()
                var quote = [String(text.dropFirst()).trimmingCharacters(in:.whitespaces)]
                while i < lines.count && lines[i].hasPrefix(">") {
                    quote.append(String(lines[i].dropFirst()).trimmingCharacters(in:.whitespaces))
                    i += 1
                }
                items.append(.quote(quote.joined(separator:"\n")))
                continue
            }
            if i < lines.count, text.contains("|"), separator(lines[i]) {
                let head = cells(text)
                var end = i + 1
                while end < lines.count && lines[end].contains("|") { end += 1 }
                if head.count == cells(lines[i]).count, head.count * (end-i) <= 144 {
                    let rows = lines[(i+1)..<end].map { cells($0) }
                    if rows.allSatisfy({ $0.count == head.count }) {
                        flush(); items.append(.table([head] + rows)); i = end; continue
                    }
                }
            }
            if text.hasPrefix("- [ ] ") { paragraph.append("☐  " + String(text.dropFirst(6))) }
            else if text.lowercased().hasPrefix("- [x] ") { paragraph.append("☑  " + String(text.dropFirst(6))) }
            else if ["- ","* ","+ "].contains(String(text.prefix(2))) {
                paragraph.append("•  " + String(text.dropFirst(2)))
            } else { paragraph.append(lines[i-1]) }
        }
        flush()
        return items
    }

    private func inline(_ text: String) -> Text {
        // 不把目的地址藏在链接文字中。含图片、链接或标签的原文保持可见。
        if text.contains("](") || text.contains("<") { return Text(verbatim:text) }
        let options = AttributedString.MarkdownParsingOptions(interpretedSyntax:.inlineOnlyPreservingWhitespace)
        guard var value = try? AttributedString(markdown:text,options:options) else { return Text(verbatim:text) }
        value.link = nil
        return Text(value)
    }
    private func grid(_ rows: [[String]]) -> some View {
        ScrollView(.horizontal,showsIndicators:false) {
            Grid(alignment:.leading,horizontalSpacing:0,verticalSpacing:0) {
                ForEach(rows.indices,id:\.self) { i in
                    GridRow {
                        ForEach(rows[i].indices,id:\.self) { j in
                            inline(rows[i][j]).font(.subheadline).fontWeight(i == 0 ? .semibold : .regular)
                                .frame(maxWidth:210,alignment:.leading).padding(.vertical,10).padding(.horizontal,12)
                        }
                    }.background(i == 0 ? Color.accentColor.opacity(0.12) : Color.secondary.opacity(0.05))
                    if i+1 < rows.count { Divider().gridCellUnsizedAxes(.horizontal) }
                }
            }.clipShape(RoundedRectangle(cornerRadius:14))
        }
    }
    @ViewBuilder private func part(_ piece: Piece) -> some View {
        switch piece {
        case .text(let s): inline(s).lineSpacing(6)
        case .literal(let s): Text(verbatim:s).lineSpacing(6)
        case .heading(let level, let s):
            inline(s).font(level == 1 ? .title2 : level == 2 ? .title3 : .headline).bold()
        case .quote(let s):
            inline(s).lineSpacing(5).foregroundStyle(.secondary).padding(.leading,14)
                .overlay(alignment:.leading) { Capsule().fill(.tint).frame(width:3) }
        case .rule: Divider()
        case .table(let rows): grid(rows)
        case .code(let lang, let s):
            VStack(spacing:0) {
                HStack {
                    Text(verbatim:lang.isEmpty ? "代码" : lang).font(.footnote).lineLimit(1)
                    Spacer()
                    Button { UIPasteboard.general.string = s } label: {
                        Image(systemName:"doc.on.doc").frame(width:44,height:44)
                    }.accessibilityLabel("复制代码")
                }.padding(.leading,14).foregroundStyle(.secondary)
                Divider()
                ScrollView(.horizontal,showsIndicators:false) {
                    Text(verbatim:s).font(.system(.subheadline,design:.monospaced))
                        .lineSpacing(4).fixedSize().padding(14)
                }
            }.background(Color.secondary.opacity(0.09),in:RoundedRectangle(cornerRadius:16))
        }
    }
    var body: some View {
        let items = Self.parse(source)
        VStack(alignment:.leading,spacing:12) {
            ForEach(items.indices,id:\.self) { i in part(items[i]) }
        }.textSelection(.enabled).frame(maxWidth:.infinity,alignment:.leading)
    }
}

/// 同一个请求只追加新内容。保留已结束的段落，代码围栏内的空行不能切开。
struct StreamingSections {
    private(set) var finished: [String] = []
    private(set) var tail = ""
    private var offset = 0

    mutating func update(_ source: String) {
        if source.isEmpty { self = StreamingSections(); return }
        let suffix = String(decoding:source.utf8.dropFirst(offset),as:UTF8.self)
        tail = suffix
        guard finished.count < 96, suffix.contains("\n\n") || suffix.contains("\r\n\r\n") else { return }
        var fence = ""
        var end = 0
        var last = 0
        for line in suffix.components(separatedBy:"\n").dropLast() {
            end += line.utf8.count + 1
            let trimmed = line.trimmingCharacters(in:.whitespacesAndNewlines)
            if !fence.isEmpty {
                if trimmed.hasPrefix(fence) && trimmed.allSatisfy({ $0 == fence.first }) { fence = "" }
            } else if trimmed.hasPrefix("```") || trimmed.hasPrefix("~~~") {
                fence = String(trimmed.prefix { $0 == trimmed.first })
            } else if trimmed.isEmpty { last = end }
        }
        if last > 0 {
            let segment = String(decoding:suffix.utf8.prefix(last),as:UTF8.self)
            if !segment.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty { finished.append(segment) }
            offset += last
            tail = String(decoding:suffix.utf8.dropFirst(last),as:UTF8.self)
        }
    }
}
