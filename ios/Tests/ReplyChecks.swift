import Foundation

// 独立编译时仅替代个人页里的错误类型。只使用合成数据，不配置账户或建立连接。
enum Official {
    enum Failure: Error { case denied }
}

@main
struct ReplyChecks {
    static func bytes(_ value: String) -> AsyncStream<UInt8> {
        AsyncStream { sink in
            for byte in value.utf8 { sink.yield(byte) }
            sink.finish()
        }
    }

    static func fixture(_ reason: String?, stream: Bool) throws -> String {
        var choice: [String:Any] = ["index":0, (stream ? "delta" : "message"):["content":"尾🌱"]]
        if let reason { choice["finish_reason"] = reason }
        let choices: [[String:Any]] = [["index":1, "finish_reason":"length"],choice]
        let data = try JSONSerialization.data(withJSONObject:["choices":choices])
        let json = String(decoding:data,as:UTF8.self)
        return stream ? "data: " + json + "\r\n\r\n" : json
    }

    static func history() throws {
        var chat = Conversation()
        for i in 0..<80 {
            chat.messages += [Line(role:"user",content:"q\(i)"),Line(role:"assistant",content:"a\(i)")]
        }
        let ordinary = try ChatContext(chat.messages,before:160,prompt:"x",extended:false)
        let expanded = try ChatContext(chat.messages,before:160,prompt:"x",extended:true)
        precondition(ordinary.turns == 10 && expanded.turns == 64 && expanded.omitted == 16)
        chat.extendedContext = true
        let old = try AnswerVersions(chat,id:chat.messages[127].id,space:UUID())
        let previous = try old.context(chat)
        precondition(previous.count == 126 && previous.last?.content == "a62")
        let big = String(repeating:"界",count:33000)
        let rows = [Line(role:"user",content:"big"),Line(role:"assistant",content:big),
                    Line(role:"user",content:"后"),Line(role:"assistant",content:"🌱")]
        let short = try ChatContext(rows,before:4,prompt:"x",extended:true)
        precondition(short.turns == 1 && short.bytes == 104)
    }

    static func archive() throws {
        let scope = "JVaDbouamPpaf55AFYhf+wfnZ0L24pODrb/WytmcnOg="
        let raw = Data(base64Encoded:"UE9SVEEyTU1NTU1NTU1NTU1Ni1AhU7Sli2AFM1JfnnW1l0lnVZI/m0P6YHiVKwfO7zXOfON43aaDV39LgFWfUP8IUNyxVioVwKVwId6r9AO8joZNwlShDylgE4t43o5IHEgr6lFFecf+HM1FtJ5humKgBYxTuJKEBbU8T49y/A8I7KaDCVnLoN8f8RUGtHMHqjvEavnn5zCKPcgAJPRZU9byEJOfM6y3tsaboIG0Sgo8vdORAwOVLHv9sTM9uoDvz74wNV5mRsCDlN2n+kqCEFF8gCGXt94GyZBNqETOoa9WXYeCacHCDxzbmkMZCM5dcpcDXfusI2tY")!
        let code = "JycnJycnJycnJycnJycnJycnJycnJycnJycnJycnJyc="
        let plan = try ChatArchive.restore(raw,code:code,scope:scope,id:UUID(),existing:[])
        var chat = plan.additions[0]
        let choice = try AnswerVersions(chat,id:chat.messages[1].id,space:UUID())
        precondition(choice.selected == 1 && choice.answers.map(\.content) == ["初答","中间","末答🌱"])
        chat.messages[1].thought = Thought(summary:true,text:"hidden")
        chat.extendedContext = true
        let (cipher,secret) = try ChatArchive.export([chat,chat],scope:scope,allVersions:true)
        let copy = try ChatArchive.restore(cipher,code:secret,scope:scope,id:UUID(),existing:[])
        precondition(copy.additions.count == 2 && copy.additions[0].extendedContext != true)
        let answer = copy.additions[0].messages[1]
        precondition(answer.thought == nil && answer.answerIndex == 1 && answer.otherAnswers?.count == 2)
        let again = try ChatArchive.restore(cipher,code:secret,scope:scope,id:UUID(),existing:copy.additions)
        precondition(again.additions.isEmpty)
        let (legacy,legacyCode) = try ChatArchive.export([chat],scope:scope)
        let v1 = try ChatArchive.restore(legacy,code:legacyCode,scope:scope,id:UUID(),existing:[])
        precondition(v1.additions[0].messages[1].otherAnswers == nil)
        do {
            _ = try ChatArchive.restore(cipher,code:secret,scope:"another",id:UUID(),existing:[])
            fatalError("mixed spaces")
        } catch ChatArchive.Issue.wrongSpace {}
    }

    @MainActor static func activity() async throws {
        let day = "2026-12-14", since = "2026-09-16"
        var log = RequestLog()
        let probe = log.begin(temporary:false)!
        probe.sending()
        let frame = try fixture("stop",stream:true)
        let trailer = "data: {\"choices\":[],\"usage\":{\"total_tokens\":8}}\n\n"
        _ = try await Reply.decode(bytes(frame+trailer+trailer),sse:true,probe:probe) { _,_ in }
        log.finish(.completed,day:day,since:since)
        log.finish(.cancelled,day:day,since:since)
        let cut = log.begin(temporary:false)!
        cut.sending()
        cut.observe(["total_tokens":true])
        log.finish(.cancelled,day:day,since:since)
        let temp = log.begin(temporary:true)
        precondition(temp == nil)
        log.finish(.failed,day:day,since:since)
        let restored = try JSONDecoder().decode(RequestLog.self,from:JSONEncoder().encode(log))
        let row = restored.days[day]!
        precondition(row.completed == 1 && row.cancelled == 1 && row.failed == 0)
        precondition(row.knownTokens == 8 && row.reported == 1 && row.possiblyBilled == 1)
    }

    @MainActor static func main() async throws {
        try history()
        try archive()
        try await activity()
        let start = "\u{feff}data: {\"choices\":[{\"delta\":{\"content\":\"前\"}}]}\r\r"
        let done = "data: [DONE]\n\n"
        let failures: [(String,Reply.Incomplete)] = [
            ("length",.limit), ("max_tokens",.limit), ("max_output_tokens",.limit),
            ("content_filter",.filtered), ("safety",.filtered), ("refusal",.filtered),
            ("tool_calls",.tool), ("function_call",.tool), ("tool_use",.tool),
            ("error",.invalid), ("unknown",.invalid), ("",.invalid)
        ]
        for stream in [true,false] {
            let prefix = stream ? start : ""
            let suffix = stream ? done : ""
            for (reason,failure) in failures {
                let wire = try prefix + fixture(reason,stream:stream) + suffix
                var last = ""
                do {
                    _ = try await Reply.decode(bytes(wire),sse:stream) { value,_ in last = value }
                    fatalError("accepted \(reason)")
                } catch let error as Reply.Incomplete {
                    precondition(error == failure)
                    let partial = (stream ? "前" : "") + (failure == .limit ? "尾🌱" : "")
                    precondition(last == partial)
                }
            }
            let reasons: [String?] = [nil,"stop","completed","end_turn","stop_sequence"]
            for reason in reasons {
                let wire = try prefix + fixture(reason,stream:stream) + (reason == nil ? suffix : "")
                let (answer,_) = try await Reply.decode(bytes(wire),sse:stream) { _,_ in }
                precondition(answer == (stream ? "前尾🌱" : "尾🌱"))
            }
        }
        let interrupted = try start + fixture(nil,stream:true)
        var tail = ""
        do {
            _ = try await Reply.decode(bytes(interrupted),sse:true) { value,_ in tail = value }
            fatalError("accepted EOF")
        } catch Reply.Incomplete.invalid {
            precondition(tail == "前尾🌱")
        }
        print("PASS reply completion, primary choice and interrupted text")
    }
}
