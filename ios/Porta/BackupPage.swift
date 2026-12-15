import SwiftUI
import UniformTypeIdentifiers

private struct EncryptedFile: FileDocument {
    static var readableContentTypes: [UTType] { [.data] }
    let bytes: Data
    init(_ bytes: Data) { self.bytes = bytes }
    init(configuration: ReadConfiguration) throws {
        guard let data = configuration.file.regularFileContents, data.count <= 4_194_304 else {
            throw ChatArchive.Issue.invalid
        }
        bytes = data
    }
    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        FileWrapper(regularFileWithContents:bytes)
    }
}

struct BackupPage: View {
    @EnvironmentObject private var store: ChatStore
    @State private var document: EncryptedFile?
    @State private var recovery = ""
    @State private var code = ""
    @State private var saving = false
    @State private var reading = false
    @State private var busy = false
    @State private var notice = ""
    @State private var plan: ArchivePlan?
    @State private var confirm = false
    @State private var operation = UUID()

    private func clear() {
        operation = UUID()
        busy = false
        document = nil
        plan = nil
        recovery = ""
        code = ""
        notice = ""
    }
    private func prepare(_ file: URL? = nil) {
        let entered = code.trimmingCharacters(in:.whitespacesAndNewlines)
        clear()
        guard !store.temporary, !store.locked, store.pending == nil,
              let scope = try? ChatArchive.scope(store.service,store.official) else {
            notice = "请先配置当前空间的模型服务。"
            return
        }
        let id = store.spaceID, token = operation, chats = store.chats
        busy = true
        Task { @MainActor in
            defer { if token == operation { busy = false } }
            do {
                if let file {
                    let result = try await Task.detached {
                        try ChatArchive.restore(ChatArchive.read(file),code:entered,scope:scope,id:id,existing:chats)
                    }.value
                    guard operation == token, store.spaceID == id else { return }
                    if result.additions.isEmpty { notice = "对话已存在，未作修改。"; return }
                    plan = result
                    confirm = true
                } else {
                    let (bytes,key) = try await Task.detached { try ChatArchive.export(chats,scope:scope) }.value
                    guard operation == token, store.spaceID == id else { return }
                    document = EncryptedFile(bytes)
                    recovery = key
                }
            } catch {
                guard operation == token, store.spaceID == id else { return }
                switch error {
                case ChatArchive.Issue.wrongSpace: notice = "请切换到备份时的服务、空间与密钥。"
                case ChatArchive.Issue.full: notice = "超出容量限制，最多 100 条对话、4 MB。"
                case ChatArchive.Issue.empty: notice = "暂无可备份的完整对话。"
                default: notice = "操作失败，请检查恢复码、文件和存储空间。"
                }
            }
        }
    }

    var body: some View {
        Form {
            Section("当前空间") {
                Text("只备份已完成的文字问答、标题和标记。需要相同的服务、空间和密钥才能恢复。")
                if document == nil {
                    Button("生成加密备份") { prepare() }
                } else {
                    Text("长按复制，单独保存恢复码。丢失后无法找回。")
                    Text(recovery).font(.body.monospaced()).textSelection(.enabled).privacySensitive()
                    Button("已保存恢复码，选择文件位置") { saving = true }
                    Button("取消",role:.cancel) { clear() }
                }
            }
            if document == nil {
                Section("从备份恢复") {
                    SecureField("恢复码",text:$code).autocorrectionDisabled().textInputAutocapitalization(.never)
                    Button("选择 .porta 文件并验证") { reading = true }.disabled(code.isEmpty)
                }
            }
            if busy { ProgressView() }
            if !notice.isEmpty { Text(notice).font(.footnote) }
        }
        .disabled(busy)
        .navigationTitle("加密备份与恢复")
        .onChange(of:store.spaceID) { _,_ in clear() }
        .fileExporter(isPresented:$saving,document:document,contentType:.data,defaultFilename:"Porta.porta") { result in
            switch result {
            case .success: clear(); notice = "已写入加密备份。"
            case .failure: notice = "文件未保存，请重试。"
            }
        }
        .fileImporter(isPresented:$reading,allowedContentTypes:[.data]) { result in
            if case .success(let url) = result { prepare(url) }
            else { notice = "无法打开文件。" }
        }
        .confirmationDialog("追加 \(plan?.additions.count ?? 0) 条对话？",isPresented:$confirm,titleVisibility:.visible) {
            Button("追加到当前空间") {
                guard let plan else { return }
                do {
                    try store.appendBackup(plan)
                    clear()
                    notice = "已追加对话，现有草稿和设置保留。"
                } catch {
                    clear()
                    notice = "未能保存，请检查当前空间与设备存储。"
                }
            }
            Button("取消",role:.cancel) { clear() }
        } message: { Text("已跳过相同的问答，不覆盖本机已有内容。") }
    }
}
