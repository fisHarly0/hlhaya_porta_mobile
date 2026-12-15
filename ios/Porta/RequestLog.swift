import Foundation
import CoreFoundation

// 仅在本次请求存活。解码在后台运行，停止操作在主线程读取快照。
final class UsageProbe: @unchecked Sendable {
    private let lock = NSLock()
    private var sent = false
    private var streaming = false
    private var tokens: Int?
    func sending() { lock.withLock { sent = true } }
    func stream() { lock.withLock { streaming = true } }
    func observe(_ usage: [String:Any]?) {
        guard let number = usage?["total_tokens"] as? NSNumber,
              CFGetTypeID(number) != CFBooleanGetTypeID(),
              let value = Int(exactly:number.doubleValue), (0...2147483647).contains(value) else { return }
        lock.withLock { tokens = value }
    }
    func snapshot() -> (sent: Bool,streaming: Bool,tokens: Int?) {
        lock.withLock { (sent,streaming,tokens) }
    }
}

struct RequestLog: Codable {
    enum Outcome { case completed, interrupted, failed, cancelled }
    struct Day: Codable {
        var completed = 0, interrupted = 0, failed = 0, cancelled = 0
        var possiblyBilled = 0, reported = 0, knownTokens = 0
    }
    private(set) var days: [String:Day] = [:]
    private var live: UsageProbe?
    private enum CodingKeys: String, CodingKey { case days }
    mutating func begin(temporary: Bool) -> UsageProbe? {
        live = temporary ? nil : UsageProbe()
        return live
    }
    @discardableResult
    mutating func finish(_ outcome: Outcome, day: String, since: String) -> Bool {
        guard let snapshot = live?.snapshot() else { return false }
        live = nil
        days = days.filter { $0.key >= since && $0.key <= day }
        var row = days[day] ?? Day()
        switch outcome {
        case .completed: row.completed += 1
        case .failed where !snapshot.streaming: row.failed += 1
        case .interrupted, .failed: row.interrupted += 1
        case .cancelled: row.cancelled += 1
        }
        if snapshot.sent && outcome != .completed { row.possiblyBilled += 1 }
        if let count = snapshot.tokens, row.knownTokens <= Int.max - count {
            row.reported += 1
            row.knownTokens += count
        }
        days[day] = row
        return true
    }
}
