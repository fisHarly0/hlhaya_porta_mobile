import SwiftUI
import UIKit

@main @MainActor struct PortaApp: App {
    @StateObject private var store = ChatStore()
    // 空间切换会重建 Home，开场只应在冷启动或手动重播时出现。
    @State private var first = true
    @AppStorage("mode") private var mode = 0
    var body: some Scene {
        WindowGroup {
            Home(first:$first).id(store.spaceID).environmentObject(store)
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

private struct ReplyHeight: PreferenceKey {
    static var defaultValue: CGFloat { 0 }
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = max(value,nextValue()) }
}

private struct Home: View {
    @EnvironmentObject var store: ChatStore
    @Environment(\.colorScheme) var scheme
    @Environment(\.accessibilityReduceMotion) var reduced
    @AppStorage("intro") var intro = true
    @AppStorage("introSeen") private var introSeen = false
    @Environment(\.scenePhase) private var phase
    @AppStorage("stream") private var stream = true
    @State private var following = true
    @State private var opened = Set<UUID>()
    @Binding var first: Bool
    @State private var replay = false
    @State private var sheet: Sheet?
    @State private var choosing = false
    @State private var leaving = false
    @FocusState private var typing: Bool

    private var dark: Bool { scheme == .dark }
    private var accent: Color { .ink(dark ? 0x3ae8a5 : 0x0e6b47) }
    private var paper: Color { .ink(dark ? 0x000000 : 0xf5f2e9) }
    private var surface: Color { .ink(dark ? 0x061a12 : 0xfaf8f2) }
    private var bubble: Color { .ink(dark ? 0x0a2a1e : 0xe2ede7) }
    private var playing: Bool { !reduced && (first && intro || replay) }
    private func finishOpening() {
        if first && intro && !reduced { introSeen = true }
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
            Spacer()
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
                .frame(width:77,height:77)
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
                if let note = line.thought {
                    ThoughtPanel(note:note,answerID:line.id,waitingSince:nil,paper:paper,
                                 opened:$opened,following:$following)
                }
                RichReply(source:line.content).equatable()
                HStack(spacing:0) {
                    CopyAction(text:line.content,label:"复制回复",alignment:.leading)
                    ShareLink(item:line.content) {
                        Image(systemName:"square.and.arrow.up").frame(width:44,height:44)
                    }.accessibilityLabel("分享回复")
                    Button {
                        let draft = "> " + line.content.replacingOccurrences(of:"\n",with:"\n> ") + "\n\n" + store.draft
                        guard draft.count <= 8000 else { store.error = "引用太长，请选择部分文字复制。"; return }
                        store.draft = draft
                        typing = true
                    } label: { Image(systemName:"quote.bubble").frame(width:44,height:44) }
                    .accessibilityLabel("引用回复")
                    Button { store.branch(before:line); typing = true } label: {
                        Image(systemName:"arrow.triangle.branch").frame(width:44,height:44)
                    }.accessibilityLabel("编辑提问并新开分支").disabled(store.temporary)
                }.font(.subheadline).foregroundStyle(.secondary).disabled(store.pending != nil)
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
                        VStack(alignment:.leading,spacing:4) {
                            if store.thought != nil || store.partial.isEmpty {
                                ThoughtPanel(note:store.thought,answerID:store.replyID,
                                             waitingSince:store.partial.isEmpty ? store.sentAt : nil,
                                             paper:paper,opened:$opened,following:$following)
                            }
                            if !store.partial.isEmpty {
                                let sections = store.sections
                                VStack(alignment:.leading,spacing:12) {
                                    ForEach(sections.finished.indices,id:\.self) { i in
                                        RichReply(source:sections.finished[i]).equatable()
                                    }
                                    if !sections.tail.isEmpty { RichReply(source:sections.tail,streaming:true).equatable() }
                                }
                            }
                        }.background {
                            GeometryReader { box in
                                Color.clear.preference(key:ReplyHeight.self,value:box.size.height)
                            }
                        }
                    }
                    if !store.interrupted.isEmpty {
                        RichReply(source:store.interrupted).equatable()
                            .frame(maxWidth:.infinity,alignment:.leading)
                        Button("复制未完成的回复",systemImage:"doc.on.doc") {
                            UIPasteboard.general.string = store.interrupted
                        }.font(.footnote)
                    }
                    Color.clear.frame(height:1).id("end")
                }.padding(18)
            }
            .scrollDismissesKeyboard(.interactively)
            .onChange(of:typing) { _, focused in
                if focused && following { proxy.scrollTo("end",anchor:.bottom) }
            }
            .onReceive(NotificationCenter.default.publisher(for:UIResponder.keyboardDidShowNotification)) { _ in
                if typing && following { proxy.scrollTo("end",anchor:.bottom) }
            }
            .simultaneousGesture(DragGesture(minimumDistance:9).onChanged { gesture in
                let dy=gesture.translation.height
                if dy > 8 && dy > abs(gesture.translation.width) { following = false }
            })
            .overlay(alignment:.bottom) {
                if !following {
                    Button {
                        following = true
                        withAnimation(reduced ? nil : .easeOut(duration:0.23)) { proxy.scrollTo("end",anchor:.bottom) }
                    } label: {
                        Image(systemName:"arrow.down").frame(width:44,height:44)
                            .background(surface,in:Circle()).shadow(color:.black.opacity(0.1),radius:4)
                    }.accessibilityLabel("回到最新").padding(8)
                }
            }
            .onChange(of:store.current.id,initial:true) { _, _ in
                opened.removeAll()
                following = store.searchLine == nil
                if let hit = store.searchLine { proxy.scrollTo(hit,anchor:.top) }
                else { proxy.scrollTo("end") }
            }
            .onChange(of:store.searchLine) { _, hit in
                if let hit { following = false; proxy.scrollTo(hit,anchor:.top) }
            }
            .onChange(of:store.current.messages.last?.id) { _, _ in if following { proxy.scrollTo("end") } }
            .onChange(of:store.pending?.id) { _, id in if id != nil { following = true; proxy.scrollTo("end") } }
            .onPreferenceChange(ReplyHeight.self) { height in
                guard height>0, following, store.pending != nil else { return }
                withAnimation(reduced ? nil : .easeOut(duration:0.13)) { proxy.scrollTo("end",anchor:.bottom) }
            }
        }
    }

    private var composer: some View {
        HStack(alignment:.bottom,spacing:2) {
            Menu {
                Button("添加图片",systemImage:"photo") {
                    if store.service.model.isEmpty { sheet = .settings }
                    else { choosing = true }
                }.disabled(store.loadingPhoto != nil)
                if !store.temporary {
                    Button("临时对话",systemImage:"bubble.left") {
                        if store.service.model.isEmpty { sheet = .settings }
                        else { store.toggleTemporary() }
                    }
                }
                Divider()
                ForEach(ideas.indices,id:\.self) { i in Button(ideas[i].0) { use(i) } }
            } label: {
                Image(systemName:"plus").frame(width:44,height:44)
            }.disabled(store.pending != nil).accessibilityLabel("写作工具")
            HStack(alignment:.bottom,spacing:6) {
                TextField("给 Porta 发消息",text:$store.draft,axis:.vertical)
                    .lineLimit(1...5).focused($typing).padding(.vertical,11).padding(.leading,1)
                    .disabled(store.pending != nil).opacity(store.pending == nil ? 1 : 0)
                Button {
                    if store.pending != nil { store.stop() }
                    else if store.service.model.isEmpty { sheet = .settings }
                    else { typing = false; store.send(stream:stream) }
                } label: {
                    Image(systemName:store.pending == nil ? "arrow.up" : "stop.fill").bold()
                        .foregroundStyle(paper).frame(width:38,height:38).background(accent,in:Circle())
                        .frame(width:44,height:44).contentShape(Circle())
                }
                .accessibilityLabel(store.pending == nil ? "发送" : "停止")
                .disabled(store.loadingPhoto != nil || store.pending == nil && store.draft.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty)
            }
        }.padding(6).background(surface,in:RoundedRectangle(cornerRadius:28))
            .overlay(RoundedRectangle(cornerRadius:28).stroke(.secondary.opacity(0.18)))
            .shadow(color:.black.opacity(0.05),radius:5,y:2).padding(.horizontal,14).padding(.vertical,10).disabled(store.locked)
    }

    var body: some View {
        VStack(spacing:0) {
            if store.temporary {
                HStack {
                    VStack(alignment:.leading) {
                        Text("临时对话").font(.headline)
                        Text("本机不保存，服务方仍可能留存和计费").font(.caption)
                    }
                    Spacer()
                    Button("结束") { leaving = true }.disabled(store.pending != nil)
                        .confirmationDialog("结束后将清除本次对话和草稿",isPresented:$leaving,titleVisibility:.visible) {
                            Button("结束临时对话",role:.destructive) { store.toggleTemporary() }
                        }
                }.padding(.horizontal).frame(minHeight:54)
            } else { header }
            if store.current.messages.isEmpty && store.pending == nil && store.interrupted.isEmpty {
                ViewThatFits(in:.vertical) {
                    welcome
                    ScrollView { welcome }
                }.frame(maxWidth:.infinity,maxHeight:.infinity)
            } else { messages }
            if !store.error.isEmpty { Text(store.error).font(.footnote).foregroundStyle(.red).padding(10) }
            PhotoControls(choosing:$choosing)
            composer
        }
        .background(paper.ignoresSafeArea()).tint(accent)
        .simultaneousGesture(DragGesture(minimumDistance:18).onEnded { drag in
            guard !playing, !typing, !store.temporary, !store.locked, store.pending == nil, sheet == nil,
                  drag.startLocation.x < 18, drag.translation.width > 68,
                  drag.translation.width > abs(drag.translation.height)*1.5 else { return }
            sheet = .history
        })
        .allowsHitTesting(!playing)
        .accessibilityHidden(playing)
        .overlayPreferenceValue(MarkAnchor.self) { target in
            if playing { Opening(anchor:target,paper:paper,full:replay || !introSeen,finish:finishOpening) }
        }
        .onAppear { if !intro || reduced { finishOpening() } }
        .onChange(of:reduced) { _, off in if off { finishOpening() } }
        .onChange(of:phase) { _, state in if state == .background { finishOpening(); store.flush() } }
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
    @State private var bin = false
    @State private var archived = false
    @State private var limit = 24
    @State private var renameItem: Conversation?
    @State private var title = ""
    @State private var eraseItem: Conversation?

    private func group(_ item: Conversation) -> String {
        if bin { return "回收站" }
        if item.pinned == true { return "置顶" }
        guard let date = item.updated else { return "更早" }
        if Calendar.current.isDateInToday(date) { return "今天" }
        if Calendar.current.isDateInYesterday(date) { return "昨天" }
        let days = Calendar.current.dateComponents([.day],from:Calendar.current.startOfDay(for:date),
                                                  to:Calendar.current.startOfDay(for:Date())).day ?? 7
        return days < 7 ? "近七天" : "更早"
    }

    @ViewBuilder private func entry(_ row: HistoryMatch) -> some View {
        let item = row.chat
        HStack {
            Button {
                if !bin {
                    store.select(item,hit:row.line)
                    dismiss()
                }
            } label: {
                VStack(alignment:.leading,spacing:4) {
                    Text(item.title).lineLimit(1).foregroundStyle(.primary)
                    Text(row.preview).font(.footnote).lineLimit(1).foregroundStyle(.secondary)
                }.frame(maxWidth:.infinity,alignment:.leading).contentShape(Rectangle())
            }.buttonStyle(.plain).disabled(bin)
            Menu {
                if bin {
                    Button("恢复对话",systemImage:"arrow.uturn.left") { store.trash(item) }
                    Button("彻底删除",systemImage:"trash",role:.destructive) { eraseItem = item }
                } else {
                    Button(item.pinned == true ? "取消置顶" : "置顶",systemImage:"pin") { store.toggle(item,\.pinned) }
                    Button(item.archived == true ? "取消归档" : "归档对话",systemImage:"archivebox") { store.toggle(item,\.archived) }
                    Button("重命名",systemImage:"pencil") { title = item.title; renameItem = item }
                    Button("移入回收站",systemImage:"trash",role:.destructive) { store.trash(item) }
                }
            } label: { Image(systemName:"ellipsis").frame(width:44,height:44) }
            .accessibilityLabel("管理对话")
        }
    }

    var body: some View {
        let term = query.trimmingCharacters(in:.whitespacesAndNewlines)
        let cap = term.isEmpty ? Int.max : limit
        let rows = HistoryMatch.rows(store.chats,query:term,bin:bin,archived:archived,
                                     limit:term.isEmpty ? Int.max : cap+1,draft:store.savedDraft)
        let groups = Dictionary(grouping:rows.prefix(cap)) { group($0.chat) }
        let blank = store.newChatDraft
        let showDraft = !bin && !archived && !blank.isEmpty && (term.isEmpty || blank.localizedCaseInsensitiveContains(term))
        List {
            if !bin && !archived && term.isEmpty { Button("新建对话",systemImage:"square.and.pencil") { store.select(); dismiss() } }
            if showDraft {
                Button { store.select(); dismiss() } label: {
                    Label("草稿 · " + HistoryMatch.snippet(blank,near:blank.range(of:term,options:.caseInsensitive)?.lowerBound),systemImage:"pencil").lineLimit(1)
                }
            }
            if groups.isEmpty && !showDraft {
                Text(term.isEmpty ? (bin ? "回收站为空" : archived ? "没有已归档对话" : "聊过的内容会出现在这里") : "没有匹配的对话")
                    .font(.subheadline).foregroundStyle(.secondary)
            }
            ForEach(["置顶","今天","昨天","近七天","更早","回收站"],id:\.self) { name in
                if let items = groups[name] {
                    Section(name) { ForEach(items) { item in entry(item) } }
                }
            }
            if rows.count > cap { Button("更多匹配消息") { limit += 24 } }
            if bin || archived {
                Button("返回对话列表",systemImage:"chevron.left") { bin = false; archived = false; query = "" }
            } else {
                if store.chats.contains(where:{ $0.archived == true && $0.removed != true }) {
                    Button("已归档",systemImage:"archivebox") { archived = true; query = "" }
                }
                Button("回收站",systemImage:"trash") { bin = true; query = "" }
            }
            NavigationLink("设置") { SettingsPage(playAgain:playAgain) }
        }
        .navigationTitle(bin ? "回收站" : archived ? "已归档" : "Porta").searchable(text:$query,prompt:"搜索对话")
        .onChange(of:query) { _, _ in limit = 24 }
        .alert("重命名对话",isPresented:Binding(get:{renameItem != nil},set:{if !$0 { renameItem = nil }}),presenting:renameItem) { item in
            TextField("对话标题",text:$title)
            Button("保存") { store.rename(item,to:title) }
            Button("取消",role:.cancel) {}
        }
        .confirmationDialog("彻底删除这条对话及草稿？",isPresented:Binding(get:{eraseItem != nil},set:{if !$0 { eraseItem = nil }}),presenting:eraseItem) { item in
            Button("彻底删除",role:.destructive) { store.erase(item) }
        }
    }
}

private struct SettingsPage: View {
    let playAgain: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduced
    @EnvironmentObject var store: ChatStore
    @Environment(\.dismiss) var dismiss
    @AppStorage("mode") var mode = 0
    @AppStorage("intro") var intro = true
    @AppStorage("introSeen") private var introSeen = false
    @AppStorage("stream") private var stream = true
    @State private var clearChats = false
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
        if store.requiresCleanup(for:next) {
            notice = "请先保存需要的内容并清空旧对话和草稿，再切换服务或密钥。"; return
        }
        do { try store.save(next); dismiss() }
        catch { notice = "请检查 HTTPS 地址、密钥、模型和设备锁定状态。" }
    }

    var body: some View {
        Form {
            NavigationLink("个人记录") { PersonalView() }
            if store.official {
                Picker("官方模型",selection:Binding(get:{store.service.model},set:store.choose)) {
                    ForEach(store.officialModels,id:\.self) { Text($0).tag($0) }
                }
                Button("退出授权",role:.destructive) { store.leave() }
            } else { Section("模型服务") {
                Group {
                    TextField("服务地址",text:$address).keyboardType(.URL)
                    SecureField(store.service.key.isEmpty ? "API Key" : "留空保留原密钥",text:$key)
                    TextField("模型 ID",text:$model)
                }.autocorrectionDisabled().textInputAutocapitalization(.never)
                Text("发送后，问题和最近的对话会交给你选择的服务处理。").font(.footnote)
                Button("保存",action:save)
                if !notice.isEmpty { Text(notice).foregroundStyle(.red) }
            }
            }
            Section("对话") { Toggle("流式回复",isOn:$stream) }
            Section("外观") {
                Picker("主题",selection:$mode) {
                    Text("跟随系统").tag(0)
                    Text("浅色").tag(1)
                    Text("深色").tag(2)
                }
                Toggle("开场动画",isOn:$intro)
                Button("重播开场",action:playAgain).disabled(reduced)
            }
            NavigationLink("加密备份与恢复") { BackupPage() }
            Button("清空历史对话",role:.destructive) { clearChats = true }
                .confirmationDialog("清空对话、草稿和回收站？",isPresented:$clearChats) {
                    Button("确认清空",role:.destructive) {
                        do { try store.clearHistory(); dismiss() } catch { notice = "清除失败，请检查本机存储。" }
                    }
                }
            if !store.official { Button("清除本机数据",role:.destructive) { confirm = true } }
        }
        .navigationTitle("设置").navigationBarTitleDisplayMode(.inline)
        .onAppear { address = store.service.base; model = store.service.model }
        .confirmationDialog("删除本机及所有官方空间的对话和密钥？",isPresented:$confirm) {
            Button("清除",role:.destructive) {
                do { try store.clear(); dismiss() } catch { notice = "清除失败，请检查本机存储。" }
            }
        }
    }
}
