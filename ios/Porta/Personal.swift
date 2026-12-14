import Foundation
import SwiftUI

struct UsagePoint: Codable {
    var date: String?
    var model: String?
    var requests: Int
    var total_tokens: Int?
    var actual_cost: Double?
}
struct UsageSnapshot: Decodable {
    struct Quota: Decodable { var remaining: Double }
    struct Summary: Decodable { var total: UsagePoint? }
    let mode: String
    let isValid: Bool?
    let status: String?
    let unit: String?
    let balance: Double?
    let remaining: Double?
    let quota: Quota?
    let usage: Summary?
    let daily_usage: [UsagePoint]?
    let model_stats: [UsagePoint]?
    var credit: String {
        guard unit == nil || unit == "USD" else { return "额度暂不可用" }
        if mode == "quota_limited" { return "密钥剩余额度  " + Official.money(quota?.remaining ?? remaining) }
        guard mode == "unrestricted" else { return "额度暂不可用" }
        if let balance { return "钱包余额  " + Official.money(balance) }
        return remaining == -1 ? "订阅额度不限" : "订阅剩余额度  " + Official.money(remaining)
    }
}

enum Official {
    static let base = "https://api.hlhaya.cn/v1"
    enum Failure: Error { case denied }
    struct ListResult: Decodable {
        struct Item: Decodable { let id: String }
        let data: [Item]
    }
    static let zone = TimeZone(secondsFromGMT:28800)!
    static let format = Date.ISO8601FormatStyle(timeZone:zone).year().month().day()
    static func day(_ offset:Int = 0, now:Date = Date()) -> String {
        now.addingTimeInterval(Double(offset)*86400).formatted(format)
    }
    static func money(_ n:Double?) -> String {
        guard let n, n.isFinite else { return "—" }
        if n > 0 && n < 0.0001 { return "< 0.0001 USD" }
        return n.formatted(.number.precision(.fractionLength(2...4))) + " USD"
    }
    static func read(_ route:String, key:String) async throws -> Data {
        guard !key.isEmpty, key.utf8.count <= 1024, key.utf8.allSatisfy({(33...126).contains($0)}),
              let url = URL(string:base + "/" + route) else { throw Failure.denied }
        var request = URLRequest(url:url,timeoutInterval:20)
        request.setValue("Bearer " + key,forHTTPHeaderField:"Authorization")
        let config = URLSessionConfiguration.ephemeral
        config.httpShouldSetCookies = false
        config.urlCache = nil
        let session = URLSession(configuration:config,delegate:NoRedirect(),delegateQueue:nil)
        defer { session.invalidateAndCancel() }
        let (bytes,response) = try await session.bytes(for:request)
        guard let http = response as? HTTPURLResponse else { throw URLError(.badServerResponse) }
        if [401,403].contains(http.statusCode) { throw Failure.denied }
        guard (200...299).contains(http.statusCode) else { throw URLError(.badServerResponse) }
        var body = Data()
        for try await byte in bytes {
            guard body.count < 2097152 else { throw URLError(.dataLengthExceedsMaximum) }
            body.append(byte)
        }
        return body
    }
    static func load(_ key:String) async throws -> ([String],UsageSnapshot?) {
        let data = try await read("models",key:key)
        let rows = try JSONDecoder().decode(ListResult.self,from:data)
        var seen = Set<String>()
        let models = rows.data.map(\.id).filter { id in
            !id.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty && id.count <= 160 &&
            id.rangeOfCharacter(from:.controlCharacters) == nil && seen.insert(id).inserted
        }
        guard !models.isEmpty else { throw Failure.denied }
        let now = Date()
        let route = "usage?days=90&timezone=Asia%2FTaipei&start_date=" + day(-89,now:now) + "&end_date=" + day(now:now)
        var report: UsageSnapshot?
        do {
            let data = try await read(route,key:key)
            let object = try JSONSerialization.jsonObject(with:data) as? [String:Any]
            if object?["isValid"] as? Bool == false || (object?["status"] as? String ?? "active") != "active" {
                throw Failure.denied
            }
            report = try JSONDecoder().decode(UsageSnapshot.self,from:data)
        } catch Failure.denied { throw Failure.denied }
        catch { try Task.checkCancellation() }
        return (Array(models.prefix(500)),report)
    }
}

private struct ActivityCalendar: View {
    let rows: [UsagePoint]
    let local: Bool
    @State private var selected = Official.day()
    private let dates: [String]
    private let offset: Int
    init(rows:[UsagePoint],local:Bool) {
        self.rows = rows
        self.local = local
        let now = Date()
        dates = (-89...0).map { Official.day($0,now:now) }
        var calendar = Calendar(identifier:.gregorian)
        calendar.timeZone = Official.zone
        offset = (calendar.component(.weekday,from:now.addingTimeInterval(-89 * 86400))+5)%7
    }
    var body: some View {
        let index = Dictionary(rows.compactMap { row in row.date.map { ($0,row) } },uniquingKeysWith:{a,_ in a})
        let points = dates.compactMap { index[$0] }
        let peak = max(1,points.map(\.requests).max() ?? 1)
        let costs = points.compactMap(\.actual_cost)
        let tokens = points.compactMap(\.total_tokens)
        let active = points.filter { $0.requests > 0 }.count
        Section("近 90 天 · 活跃 \(active) 天") {
            LabeledContent(local ? "完成回复" : "请求次数",value:points.reduce(0){ $0 + $1.requests }.formatted())
            if !local {
                LabeledContent("Tokens",value:tokens.count == points.count ? tokens.reduce(0,+).formatted() : "—")
                LabeledContent("实际扣费",value:costs.count == points.count ? Official.money(costs.reduce(0,+)) : "—")
            }
            VStack(alignment:.leading,spacing:8) {
                ForEach(0..<7,id:\.self) { row in
                    HStack(spacing:4) {
                        Text(["一","","三","","五","","日"][row]).font(.caption2).frame(width:14)
                        ForEach(0..<((offset+96)/7),id:\.self) { column in
                            let i = column*7+row-offset
                            if dates.indices.contains(i) {
                                let date = dates[i]
                                let n = max(0,index[date]?.requests ?? 0)
                                let shade = n == 0 ? Color.secondary.opacity(0.12) :
                                    Color.accentColor.opacity(0.26+0.74*sqrt(Double(n)/Double(peak)))
                                Button { selected = date } label: {
                                    RoundedRectangle(cornerRadius:3).fill(shade)
                                        .overlay(RoundedRectangle(cornerRadius:3).stroke(.primary,lineWidth:selected == date ? 1 : 0))
                                        .frame(maxWidth:.infinity).frame(height:17)
                                }.buttonStyle(.plain).accessibilityLabel("\(date) · \(n) 次")
                            } else { Color.clear.frame(maxWidth:.infinity).frame(height:17) }
                        }
                    }
                }
                Text(selected + " · UTC+8").font(.caption).foregroundStyle(.secondary)
                if let point = index[selected] {
                    Text("\(point.requests) 次" + (local ? "" : "  ·  \(point.total_tokens?.formatted() ?? "—") tokens  ·  " + Official.money(point.actual_cost)))
                        .font(.footnote)
                } else { Text("无记录").font(.footnote) }
            }
        }
    }
}

struct PersonalView: View {
    @EnvironmentObject private var store: ChatStore
    @State private var key = ""
    @State private var notice = ""
    @State private var request: Task<Void,Never>?
    private func load() {
        guard request == nil else { return }
        let id = store.spaceID
        let token = store.official ? store.service.key : key.trimmingCharacters(in:.whitespacesAndNewlines)
        key = ""
        notice = ""
        store.invalidateReport()
        request = Task { @MainActor in
            defer { request = nil }
            do {
                let (models,report) = try await Official.load(token)
                try Task.checkCancellation()
                try store.connect(token,models:models,usage:report,scope:id)
            } catch {
                guard !Task.isCancelled, store.spaceID == id else { return }
                if case Official.Failure.denied = error {
                    store.leave()
                    notice = "授权失效或没有可用模型，请核对密钥。"
                } else { notice = "暂时无法读取，请检查网络及本机存储。" }
            }
        }
    }
    var body: some View {
        Form {
            if request != nil { ProgressView("正在读取…") }
            if !notice.isEmpty { Text(notice).foregroundStyle(.secondary) }
            if store.official {
                Section("hlhaya · 当前密钥") {
                    Text(store.report?.credit ?? "额度暂不可用").font(.title3.bold())
                    if let total = store.report?.usage?.total {
                        Text("累计 \(total.requests) 次 · " + Official.money(total.actual_cost))
                    }
                    Button("刷新模型和用量",action:load).disabled(request != nil)
                }
                if let rows = store.report?.daily_usage {
                    ActivityCalendar(rows:rows,local:false)
                } else { Text("暂无逐日统计，请稍后刷新。") }
                if let models = store.report?.model_stats {
                    Section("近 90 天 · 模型用量") {
                        ForEach(Array(models.sorted { $0.requests > $1.requests }.prefix(5).enumerated()),id:\.offset) { _,row in
                            LabeledContent(row.model ?? "—",value:"\(row.requests) 次 · " + Official.money(row.actual_cost))
                        }
                    }
                }
                Button("退出授权",role:.destructive) { request?.cancel(); store.leave() }
                Text("退出后回到本机空间，再次授权可查看此密钥的对话。站点密钥仍然有效。").font(.footnote)
            } else {
                ActivityCalendar(rows:store.localDays,local:true)
                Section("连接 hlhaya") {
                    Text("读取模型、余额和用量。官方对话将发送到 api.hlhaya.cn。本机对话不会带入。密钥仅用于当前会话。").font(.footnote)
                    SecureField("个人 API Key",text:$key).autocorrectionDisabled().textInputAutocapitalization(.never)
                    Button("授权并进入对话",action:load).disabled(key.isEmpty || request != nil)
                }
            }
        }
        .navigationTitle("个人记录")
        .onAppear { if store.official && store.report == nil { load() } }
        .onDisappear { request?.cancel(); key = "" }
    }
}
