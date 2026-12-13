import SwiftUI
import UIKit

@main @MainActor struct PortaApp: App {
    @StateObject private var store = ChatStore()
    @AppStorage("mode") private var mode = 0
    var body: some Scene {
        WindowGroup {
            Home().environmentObject(store)
                .preferredColorScheme(mode == 0 ? nil : mode == 2 ? .dark : .light)
        }
    }
}

extension Color {
    static func ink(_ rgb: Int) -> Color {
        Color(red: Double((rgb >> 16) & 255)/255,green: Double((rgb >> 8) & 255)/255,
              blue: Double(rgb & 255)/255)
    }
}

private enum Sheet: Int, Identifiable {
    case history, settings
    var id: Int { rawValue }
}

private struct Home: View {
    @EnvironmentObject var store: ChatStore
    @Environment(\.colorScheme) var scheme
    @Environment(\.accessibilityReduceMotion) var reduced
    @AppStorage("intro") var intro = true
    @Environment(\.scenePhase) private var phase
    @State private var first = true
    @State private var replay = false
    @State private var sheet: Sheet?
    @FocusState private var typing: Bool

    private var dark: Bool { scheme == .dark }
    private var accent: Color { .ink(dark ? 0x85d6be : 0x146859) }
    private var paper: Color { .ink(dark ? 0x141b1b : 0xfaf9f5) }
    private var surface: Color { .ink(dark ? 0x202a29 : 0xffffff) }
    private var bubble: Color { .ink(dark ? 0x23433d : 0xe3efe9) }
    private var playing: Bool { !reduced && (first && intro || replay) }
    private func finishOpening() {
        first = false
        replay = false
    }

    private func playAgain() {
        sheet = nil
        typing = false
        replay = true
    }
    private let ideas = [
        ("写点东西","pencil","帮我写一段",0x25936b),
        ("总结内容","doc.text","请总结下面的内容。\n",0x4688d2),
        ("找找灵感","lightbulb","请给我几个不同的创意方向。\n",0xcc8a26),
        ("翻译文字","character.book.closed","请把下面的文字翻译成自然的中文。\n",0x9164cb)
    ]

    private func use(_ index: Int) {
        store.draft = ideas[index].2 + store.draft
        typing = true
    }

    private var header: some View {
        HStack(spacing:10) {
            Button { sheet = .history } label: {
                Image(systemName:"line.3.horizontal").frame(width:44,height:44)
            }.accessibilityLabel("历史对话")
            Button { sheet = .settings } label: {
                HStack(spacing:6) {
                    Text(store.service.model.isEmpty ? "Porta" : store.service.model)
                        .font(.headline).lineLimit(1)
                    Image(systemName:"chevron.down").font(.caption)
                }
            }
            Spacer()
            Button { store.select(); typing = true } label: {
                Image(systemName:"square.and.pencil").frame(width:44,height:44)
            }.accessibilityLabel("新建对话")
        }
        .foregroundStyle(.primary).padding(.horizontal,8).padding(.vertical,4)
        .disabled(store.pending != nil || store.locked)
    }

    private var welcome: some View {
        VStack(spacing:18) {
            PortaSymbol(time:1720,dock:1,paper:paper)
                .frame(width:68,height:68)
                .anchorPreference(key:MarkAnchor.self,value:.bounds) { $0 }
                .opacity(playing ? 0 : 1)
                .accessibilityHidden(true)
            Text("今天想聊点什么？").font(.title2.bold())
            LazyVGrid(columns:[GridItem(.adaptive(minimum:120),spacing:10)],spacing:10) {
                ForEach(ideas.indices,id:\.self) { index in
                    Button { use(index) } label: {
                        HStack {
                            Image(systemName:ideas[index].1).foregroundStyle(Color.ink(ideas[index].3))
                            Text(ideas[index].0).foregroundStyle(.primary)
                        }.font(.subheadline).frame(maxWidth:.infinity,minHeight:46)
                            .background(surface,in:Capsule())
                            .overlay(Capsule().stroke(.secondary.opacity(0.2)))
                    }
                }
            }.frame(maxWidth:258)
        }.padding(.bottom,34).padding(.horizontal)
    }

    @ViewBuilder private func row(_ line: Line) -> some View {
        if line.role == "user" {
            Text(line.content).textSelection(.enabled).padding(.horizontal,16).padding(.vertical,10)
                .background(bubble,in:RoundedRectangle(cornerRadius:21)).padding(.leading,36)
                .frame(maxWidth:.infinity,alignment:.trailing)
        } else {
            VStack(alignment:.leading,spacing:4) {
                Text(line.content).lineSpacing(5).textSelection(.enabled)
                Button { UIPasteboard.general.string = line.content } label: {
                    Image(systemName:"doc.on.doc").font(.subheadline).frame(width:44,height:44,alignment:.leading)
                }.accessibilityLabel("复制回复").foregroundStyle(.secondary)
            }.frame(maxWidth:.infinity,alignment:.leading)
        }
    }

    private var messages: some View {
        ScrollViewReader { proxy in
            ScrollView {
                LazyVStack(spacing:20) {
                    ForEach(store.current.messages) { line in row(line) }
                    if let pending = store.pending {
                        row(pending)
                        ProgressView("正在回复…")
                    }
                    Color.clear.frame(height:1).id("end")
                }.padding(18)
            }
            .scrollDismissesKeyboard(.interactively)
            .onChange(of:store.current.messages.last?.id,initial:true) { _, _ in proxy.scrollTo("end") }
            .onChange(of:store.pending?.id) { _, _ in proxy.scrollTo("end") }
        }
    }

    private var composer: some View {
        HStack(alignment:.bottom,spacing:10) {
            Menu {
                ForEach(ideas.indices,id:\.self) { i in Button(ideas[i].0) { use(i) } }
            } label: {
                Image(systemName:"plus").frame(width:48,height:48).background(bubble,in:Circle())
            }.disabled(store.pending != nil).accessibilityLabel("写作工具")
            HStack(alignment:.bottom,spacing:6) {
                TextField("给 Porta 发消息",text:$store.draft,axis:.vertical)
                    .lineLimit(1...5).focused($typing).padding(.vertical,9).padding(.leading,12)
                    .disabled(store.pending != nil).opacity(store.pending == nil ? 1 : 0)
                Button {
                    if store.pending != nil { store.stop() }
                    else if store.service.model.isEmpty { sheet = .settings }
                    else { typing = false; store.send() }
                } label: {
                    Image(systemName:store.pending == nil ? "arrow.up" : "stop.fill").bold()
                        .foregroundStyle(paper).frame(width:38,height:38).background(accent,in:Circle())
                }
                .accessibilityLabel(store.pending == nil ? "发送" : "停止")
                .disabled(store.pending == nil && store.draft.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty)
            }.padding(5).background(surface,in:RoundedRectangle(cornerRadius:25))
                .overlay(RoundedRectangle(cornerRadius:25).stroke(.secondary.opacity(0.2)))
        }.padding(.horizontal,14).padding(.vertical,10).disabled(store.locked)
    }

    var body: some View {
        VStack(spacing:0) {
            header
            if store.current.messages.isEmpty && store.pending == nil {
                ViewThatFits(in:.vertical) {
                    welcome
                    ScrollView { welcome }
                }.frame(maxWidth:.infinity,maxHeight:.infinity)
            } else { messages }
            if !store.error.isEmpty { Text(store.error).font(.footnote).foregroundStyle(.red).padding(10) }
            composer
        }
        .background(paper.ignoresSafeArea()).tint(accent)
        .allowsHitTesting(!playing)
        .accessibilityHidden(playing)
        .overlayPreferenceValue(MarkAnchor.self) { target in
            if playing { Opening(anchor:target,paper:paper,finish:finishOpening) }
        }
        .onAppear { if !intro || reduced { finishOpening() } }
        .onChange(of:reduced) { _, off in if off { finishOpening() } }
        .onChange(of:phase) { _, state in if state == .background { finishOpening() } }
        .sheet(item:$sheet) { item in
            NavigationStack {
                if item == .history { History(playAgain:playAgain) }
                else { SettingsPage(playAgain:playAgain) }
            }.tint(accent)
        }
    }
}

private struct History: View {
    let playAgain: () -> Void
    @EnvironmentObject var store: ChatStore
    @Environment(\.dismiss) var dismiss
    @State private var query = ""
    var body: some View {
        List {
            Button("新建对话",systemImage:"square.and.pencil") { store.select(); dismiss() }
            Section("最近对话") {
                ForEach(store.chats.filter { chat in
                    query.isEmpty || chat.messages.contains { $0.content.localizedCaseInsensitiveContains(query) }
                }) { chat in
                    Button { store.select(chat); dismiss() } label: { Text(chat.title).lineLimit(1) }
                }
            }
            NavigationLink("设置") { SettingsPage(playAgain:playAgain) }
        }.navigationTitle("Porta").searchable(text:$query,prompt:"搜索对话")
    }
}

private struct SettingsPage: View {
    let playAgain: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduced
    @EnvironmentObject var store: ChatStore
    @Environment(\.dismiss) var dismiss
    @AppStorage("mode") var mode = 0
    @AppStorage("intro") var intro = true
    @State private var address = ""
    @State private var key = ""
    @State private var model = ""
    @State private var notice = ""
    @State private var confirm = false

    private func save() {
        let saved = store.service
        let next = Service(base:address.trimmingCharacters(in:.whitespacesAndNewlines),
                           key:key.isEmpty ? saved.key : key,model:model.trimmingCharacters(in:.whitespacesAndNewlines))
        if saved.base != next.base && key.isEmpty { notice = "请填写该地址对应的密钥。"; return }
        if !store.chats.isEmpty && (saved.base != next.base || saved.key != next.key) {
            notice = "请先清除旧对话，再切换服务或密钥。"; return
        }
        do { try store.save(next); dismiss() }
        catch { notice = "请检查 HTTPS 地址、密钥、模型和设备锁定状态。" }
    }

    var body: some View {
        Form {
            Section("模型服务") {
                Group {
                    TextField("服务地址",text:$address).keyboardType(.URL)
                    SecureField(store.service.key.isEmpty ? "API Key" : "留空保留原密钥",text:$key)
                    TextField("模型 ID",text:$model)
                }.autocorrectionDisabled().textInputAutocapitalization(.never)
                Text("发送后，问题和最近的对话会交给你选择的服务处理。").font(.footnote)
                Button("保存",action:save)
                if !notice.isEmpty { Text(notice).foregroundStyle(.red) }
            }
            Section("外观") {
                Picker("主题",selection:$mode) {
                    Text("跟随系统").tag(0)
                    Text("浅色").tag(1)
                    Text("深色").tag(2)
                }
                Toggle("开场动画",isOn:$intro)
                Button("重播开场",action:playAgain).disabled(reduced)
            }
            Button("清除本机数据",role:.destructive) { confirm = true }
        }
        .navigationTitle("设置").navigationBarTitleDisplayMode(.inline)
        .onAppear { address = store.service.base; model = store.service.model }
        .confirmationDialog("删除所有本机对话和密钥？",isPresented:$confirm) {
            Button("清除",role:.destructive) {
                do { try store.clear(); dismiss() } catch { notice = "清除失败，请检查本机存储。" }
            }
        }
    }
}
