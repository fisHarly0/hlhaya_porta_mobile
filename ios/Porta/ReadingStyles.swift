import SwiftUI
import UIKit

struct CopyAction: View {
    let text: String
    let label: String
    var alignment: Alignment = .center
    @State private var generation = 0
    @State private var confirmed = false
    @Environment(\.accessibilityReduceMotion) private var reduced

    var body: some View {
        Button {
            UIPasteboard.general.string = text
            generation += 1
            confirmed = true
        } label: {
            Image(systemName:confirmed ? "checkmark" : "doc.on.doc")
                .frame(width:44,height:44,alignment:alignment)
                .contentTransition(.opacity)
                .animation(reduced ? nil : .easeOut(duration:0.12),value:confirmed)
        }
        .accessibilityLabel(label).accessibilityValue(confirmed ? "已复制" : "")
        .task(id:generation) {
            guard confirmed else { return }
            do { try await Task.sleep(for:.milliseconds(1250)) } catch { return }
            confirmed = false
        }
    }
}

/// 着色只作用于显示副本。识别不了或过长时仍能选择、复制原文。
struct SourceBlock: View {
    let language: String
    let source: String
    @Environment(\.colorScheme) private var scheme
    @State private var wrapped = false
    private static let keywords = Set("as async await break case catch class const continue def default do else enum except export extends false final finally for from func fun function guard if import in interface is lambda let new nil not null of package private public raise return self static struct switch this throw throws true try type var void while with yield and or none print select where insert into values join update order by".split(separator:" ").map(String.init))
    private static let hash = Set(["py","python","python3","sh","shell","bash","ruby","rb","yaml","yml"])
    private static let slash = Set(["swift","java","javascript","js","ts","typescript","tsx","jsx","json","kt","kotlin","go","rust","rs","c","cpp","c++","cs"])
    private static func lexer(_ comment: String) -> NSRegularExpression? {
        let pattern = "(" + comment + #")|("(?:\\.|[^"\\\r\n])*+"|'(?:\\.|[^'\\\r\n])*+')|(\b[0-9][a-zA-Z0-9.]*\b)|(\b[a-zA-Z_][a-zA-Z_0-9]*\b)"#
        return try? NSRegularExpression(pattern:pattern)
    }
    private static let slashPattern = lexer(#"//[^\r\n]*|/\*[\s\S]*?\*/"#)
    private static let hashPattern = lexer("#[^\\r\\n]*")
    private static let sqlPattern = lexer(#"--[^\r\n]*|/\*[\s\S]*?\*/"#)

    private var highlighted: AttributedString {
        let name = language.lowercased().split(separator:" ").first.map(String.init) ?? ""
        let syntax = Self.hash.contains(name) ? Self.hashPattern :
            Self.slash.contains(name) ? Self.slashPattern : name == "sql" ? Self.sqlPattern : nil
        guard let syntax, source.utf16.count <= 32000 else { return AttributedString(source) }
        let values = scheme == .dark ? [0xa5b3ac,0x97dec1,0xffbb89,0xedaaec,0x9ecaff] :
            [0x616c69,0x11664b,0x9a4b12,0x893e87,0x245d9a]
        let colors = values.map { UIColor(Color.ink($0)) }
        let styled = NSMutableAttributedString(string:source)
        let text = source as NSString
        var count = 0
        syntax.enumerateMatches(in:source,range:NSRange(location:0,length:text.length)) { match,_,stop in
            guard let hit=match else { return }
            count += 1
            if count>1200 { stop.pointee = true; return }
            var kind = 0
            if hit.range(at:2).location != NSNotFound { kind = 1 }
            else if hit.range(at:3).location != NSNotFound { kind = 2 }
            else if hit.range(at:4).location != NSNotFound {
                if Self.keywords.contains(text.substring(with:hit.range).lowercased()) { kind = 3 }
                else if NSMaxRange(hit.range)<text.length && text.character(at:NSMaxRange(hit.range))==40 { kind = 4 }
                else { return }
            }
            styled.addAttribute(.foregroundColor,value:colors[kind],range:hit.range)
        }
        if count>1200 { return AttributedString(source) }
        return (try? AttributedString(styled,including:\.uiKit)) ?? AttributedString(source)
    }
    var body: some View {
        let code = Text(highlighted).font(.system(.subheadline,design:.monospaced)).lineSpacing(4)
        VStack(spacing:0) {
            HStack(spacing:2) {
                Text(verbatim:language.isEmpty ? "代码" : language).font(.footnote).lineLimit(1)
                Spacer()
                Button(wrapped ? "横滑" : "换行") { wrapped.toggle() }
                    .frame(minWidth:44,minHeight:44).font(.footnote)
                    .accessibilityLabel(wrapped ? "代码横向滚动" : "代码自动换行")
                CopyAction(text:source,label:"复制代码")
            }.padding(.leading,14).foregroundStyle(.secondary)
            Divider()
            if wrapped { code.frame(maxWidth:.infinity,alignment:.leading).padding(14) }
            else {
                ScrollView(.horizontal,showsIndicators:false) { code.fixedSize().padding(14) }
            }
        }.background(Color.secondary.opacity(0.09),in:RoundedRectangle(cornerRadius:16))
    }
}

/// 仅支持常用公式的文字替代和单层分式。未识别的命令不能被悄悄吞掉。
struct MathLine: View {
    let source: String
    let left: String
    let top: String
    let bottom: String
    private static let symbols = ["pm":"±","times":"×","cdot":"⋅","pi":"π","theta":"θ","alpha":"α","beta":"β","delta":"δ","Delta":"Δ","sigma":"σ","lambda":"λ","infty":"∞","ne":"≠","neq":"≠","le":"≤","ge":"≥","sum":"∑","int":"∫","sin":"sin","cos":"cos","log":"log","lim":"lim"]
    private static let digits = Array("0123456789+-")
    private static let upper = Array("⁰¹²³⁴⁵⁶⁷⁸⁹⁺⁻")
    private static let lower = Array("₀₁₂₃₄₅₆₇₈₉₊₋")

    private static func group(_ s: inout Substring) -> String? {
        guard s.first == "{" else { return nil }
        s.removeFirst()
        var depth=1, text=""
        while let ch=s.popFirst() {
            if ch == "{" { depth += 1 }
            if ch == "}" { depth -= 1; if depth==0 { return text } }
            text.append(ch)
        }
        return nil
    }
    static func pretty(_ input:String, depth:Int = 0) -> String? {
        guard input.count<=400, depth<6 else { return nil }
        var s=input[...], result=""
        while let ch=s.popFirst() {
            if ch == "\\" {
                let cmd = s.prefix { $0.isASCII && $0.isLetter }
                s=s.dropFirst(cmd.count)
                if cmd=="sqrt" {
                    guard let body=group(&s), let value=pretty(body,depth:depth+1) else { return nil }
                    result += "√("+value+")"
                } else if let symbol=symbols[String(cmd)] { result += symbol }
                else { return nil }
            } else if ch=="^" || ch=="_" {
                let value:String
                if s.first=="{" { guard let g=group(&s), !g.isEmpty else { return nil }; value=g }
                else if let c=s.popFirst() { value=String(c) }
                else { return nil }
                for c in value {
                    if c=="," && ch=="_" { result += "‚"; continue }
                    guard let i=digits.firstIndex(of:c) else { return nil }
                    result.append(ch=="^" ? upper[i] : lower[i])
                }
            } else if "{}$%&#".contains(ch) { return nil }
            else { result.append(ch) }
        }
        return result
    }
    init?(_ text:String) {
        let raw=text.trimmingCharacters(in:.whitespacesAndNewlines)
        guard !raw.isEmpty && raw.count<=400 else { return nil }
        source=raw
        if let frac=raw.range(of:"\\frac") {
            var remaining=raw[frac.upperBound...]
            guard let a=Self.group(&remaining),let b=Self.group(&remaining),
                  !a.isEmpty,!b.isEmpty,remaining.isEmpty,
                  let lhs=Self.pretty(String(raw[..<frac.lowerBound])),
                  let num=Self.pretty(a),let den=Self.pretty(b) else { return nil }
            left=lhs; top=num; bottom=den
        } else {
            guard let expr=Self.pretty(raw) else { return nil }
            left=expr; top=""; bottom=""
        }
    }
    var body: some View {
        HStack(spacing:6) {
            ScrollView(.horizontal,showsIndicators:false) {
                HStack(spacing:5) {
                    Text(verbatim:left)
                    if !top.isEmpty {
                        VStack(spacing:3) {
                            Text(verbatim:top)
                            Rectangle().frame(height:1)
                            Text(verbatim:bottom)
                        }.fixedSize()
                    }
                }.font(.system(.title3,design:.serif)).padding(14)
            }
            CopyAction(text:source,label:"复制公式")
        }.frame(minHeight:72).background(Color.secondary.opacity(0.09),in:RoundedRectangle(cornerRadius:16))
    }
}

// 和正文分开排版。用户手动展开时，流式预览换成完整的可读文本。
struct ThoughtPanel: View {
    let note: Thought?
    let answerID: UUID
    let waitingSince: TimeInterval?
    let paper: Color
    @Binding var opened: Set<UUID>
    @Binding var following: Bool
    @State private var touched = false
    @Environment(\.accessibilityReduceMotion) private var reduced
    private var expanded: Bool { opened.contains(answerID) }

    private var heading: some View {
        HStack(spacing:7) {
            PortaSymbol(time:1720,dock:1,paper:paper).frame(width:21,height:21)
                .accessibilityHidden(true)
            Text(waitingSince == nil ? (note?.title ?? "") : (note == nil ? "正在回复…" : "思考中"))
                .font(.subheadline.weight(.medium))
            if let sent = waitingSince {
                TimelineView(.periodic(from:.now,by:1)) { _ in
                    let elapsed = Int(ProcessInfo.processInfo.systemUptime - sent)
                    if elapsed > 0 { Text("·  已等待 \(elapsed) 秒").font(.footnote).monospacedDigit() }
                }
            }
            if note != nil {
                Image(systemName:"chevron.right").font(.caption.bold())
                    .rotationEffect(.degrees(expanded ? 90 : 0))
            }
        }.frame(minHeight:44).contentShape(Rectangle())
    }

    var body: some View {
        VStack(alignment:.leading,spacing:0) {
            if let note {
                Button {
                    withAnimation(reduced ? nil : .easeOut(duration:0.16)) {
                        touched = true
                        if expanded { opened.remove(answerID) }
                        else {
                            opened.insert(answerID)
                            following = false
                        }
                    }
                } label: { heading }
                .buttonStyle(.plain)
                .accessibilityLabel((expanded ? "收起" : "展开") + note.title)
                if expanded || (!touched && waitingSince != nil) {
                    let preview = (note.text.count > 52 ? "…" : "") + String(note.text.suffix(52))
                        .replacingOccurrences(of:"\n",with:" ")
                    Text(verbatim:expanded ? note.text : preview)
                        .font(.subheadline).lineSpacing(4).lineLimit(expanded ? nil : 3)
                        .textSelection(.enabled).frame(maxWidth:.infinity,alignment:.leading)
                        .padding(.leading,18)
                        .overlay(alignment:.leading) { Rectangle().fill(.secondary.opacity(0.26)).frame(width:2) }
                        .padding(.leading,10).padding(.bottom,10).transition(.opacity)
                }
            } else { heading }
        }
        .foregroundStyle(.secondary)
        .frame(maxWidth:.infinity,alignment:.leading)
        .animation(reduced ? nil : .easeOut(duration:0.16),value:waitingSince == nil)
    }
}
