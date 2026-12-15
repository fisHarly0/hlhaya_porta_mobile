import Foundation

private struct ThoughtBuffer {
    private var key: String?
    private var text = ""
    private var clipped = false
    var value: Thought? {
        guard let key else { return nil }
        return Thought(summary:key == "reasoning_summary",text:text)
    }
    mutating func append(_ fields: [String:Any]) -> Bool {
        if clipped { return false }
        if key == nil {
            key = ["reasoning_summary","reasoning_content"].first { name in
                guard let s = fields[name] as? String else { return false }
                return !s.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty
            }
        }
        guard let key, let part = fields[key] as? String, !part.isEmpty else { return false }
        let room = 8192 - text.utf16.count
        if part.utf16.count <= room { text += part }
        else {
            var prefix = Array(part.utf16.prefix(room))
            if let last = prefix.last, (0xD800...0xDBFF).contains(last) { prefix.removeLast() }
            text += String(decoding:prefix,as:UTF16.self) + "…"
            clipped = true
        }
        return true
    }
}

enum Reply {
    enum Incomplete: LocalizedError, Equatable {
        case limit, filtered, tool, invalid
        var errorDescription: String? {
            switch self {
            case .limit: return "回复达到长度上限，未写入历史。"
            case .filtered: return "服务未提供完整回复，未写入历史。"
            case .tool: return "模型请求调用工具，本次未执行，也未写入历史。"
            case .invalid: return "回复异常结束，未写入历史。"
            }
        }
    }

    private enum End {
        case unspecified, stop, limit
        init(_ choice: [String:Any], _ fields: [String:Any]) throws {
            if let call = fields["function_call"], !(call is NSNull) { throw Incomplete.tool }
            if let calls = fields["tool_calls"], !(calls is NSNull), (calls as? [Any])?.isEmpty != true {
                throw Incomplete.tool
            }
            guard let value = choice["finish_reason"], !(value is NSNull) else { self = .unspecified; return }
            switch (value as? String)?.trimmingCharacters(in:.whitespacesAndNewlines).lowercased() ?? "" {
            case "stop", "completed", "stop_sequence", "end_turn": self = .stop
            case "length", "max_tokens", "max_output_tokens": self = .limit
            case "content_filter", "safety", "refusal": throw Incomplete.filtered
            case "tool_calls", "function_call", "tool_use": throw Incomplete.tool
            default: throw Incomplete.invalid
            }
        }
    }

    private static func primary(_ data: Data,_ probe: UsageProbe?) throws -> [String:Any]? {
        guard let part = try JSONSerialization.jsonObject(with:data) as? [String:Any] else { throw Incomplete.invalid }
        if let failure = part["error"], !(failure is NSNull) { throw Incomplete.invalid }
        probe?.observe(part["usage"] as? [String:Any])
        guard let choices = part["choices"] as? [[String:Any]] else { return nil }
        for (i,choice) in choices.enumerated() {
            if let index = choice["index"], !(index is NSNull) {
                if (index as? Int) == 0 { return choice }
            } else if i == 0 { return choice }
        }
        return nil
    }

    static func ask(_ service: Service, previous: [Line], draft: String, image: Data?, stream: Bool,
                    extended: Bool = false, probe: UsageProbe? = nil,
                    progress: @MainActor (String, Thought?) -> Void) async throws -> (String, Thought?) {
        var request = URLRequest(url:try service.endpoint(),timeoutInterval:90)
        request.httpMethod = "POST"
        request.setValue("Bearer " + service.key,forHTTPHeaderField:"Authorization")
        request.setValue("application/json",forHTTPHeaderField:"Content-Type")
        request.setValue(stream ? "text/event-stream, application/json" : "application/json",forHTTPHeaderField:"Accept")
        let window = try ChatContext(previous,before:previous.count,prompt:draft,extended:extended)
        var messages = previous[window.first..<window.end].map { ["role":$0.role,"content":$0.content] as [String:Any] }
        if let image {
            let parts: [[String:Any]] = [
                ["type":"text","text":draft],
                ["type":"image_url","image_url":["url":"data:image/jpeg;base64," + image.base64EncodedString()]]
            ]
            messages.append(["role":"user","content":parts])
        } else { messages.append(["role":"user","content":draft]) }
        request.httpBody = try JSONSerialization.data(withJSONObject:[
            "model":service.model,"stream":stream,"messages":messages
        ])
        let config = URLSessionConfiguration.ephemeral
        config.httpShouldSetCookies = false
        config.urlCache = nil
        let session = URLSession(configuration:config,delegate:NoRedirect(),delegateQueue:nil)
        defer { session.invalidateAndCancel() }
        try Task.checkCancellation()
        probe?.sending()
        let (bytes,response) = try await session.bytes(for:request)
        if let http = response as? HTTPURLResponse, [401,403].contains(http.statusCode) { throw Official.Failure.denied }
        guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode)
            else { throw URLError(.badServerResponse) }
        let sse = http.mimeType?.lowercased() == "text/event-stream"
        return try await decode(bytes,sse:sse,probe:probe,progress:progress)
    }

    // 结束标记只能证明传输完成。先检查模型给出的原因，截断的正文只留在本次进度中。
    static func decode<S: AsyncSequence>(_ bytes: S, sse: Bool, probe: UsageProbe? = nil,
                    progress: @MainActor (String, Thought?) -> Void) async throws -> (String, Thought?) where S.Element == UInt8 {
        if sse { probe?.stream() }
        var data = Data()
        var count = 0
        var text = ""
        var byteCount = 0
        var emitted = 0
        var event: [String] = []
        var last = -1.0
        var notes = ThoughtBuffer()
        var complete = false
        var afterCR = false
        var firstLine = true
        do {
            for try await byte in bytes {
                count += 1
                guard count <= 2_097_152 else { throw URLError(.dataLengthExceedsMaximum) }
                if !sse { data.append(byte); continue }
                if afterCR && byte == 10 { afterCR = false; continue }
                afterCR = byte == 13
                if !afterCR && byte != 10 { data.append(byte); continue }
                guard var line = String(data:data,encoding:.utf8) else { throw Incomplete.invalid }
                data.removeAll(keepingCapacity:true)
                if firstLine && line.hasPrefix("\u{feff}") { line.removeFirst() }
                firstLine = false
                if line.hasPrefix("data:") { event.append(String(line.dropFirst(line.hasPrefix("data: ") ? 6 : 5))) }
                if !line.isEmpty || event.isEmpty { continue }
                let payload = event.joined(separator:"\n").trimmingCharacters(in:.whitespacesAndNewlines)
                event.removeAll(keepingCapacity:true)
                if payload == "[DONE]" { complete = true; break }
                if payload.isEmpty { continue }
                guard let choice = try primary(Data(payload.utf8),probe) else { continue }
                let delta = choice["delta"] as? [String:Any] ?? [:]
                let reason = try End(choice,delta)
                let piece = delta["content"] as? String ?? ""
                if complete && !piece.isEmpty { throw Incomplete.invalid }
                if reason == .stop { complete = true }
                let size = piece.utf8.count
                guard byteCount + size <= 256000 else { throw URLError(.dataLengthExceedsMaximum) }
                let firstText = text.isEmpty && !piece.isEmpty
                text += piece
                byteCount += size
                if reason == .limit { throw Incomplete.limit }
                let changed = notes.append(delta)
                if piece.isEmpty && !(changed && text.isEmpty) { continue }
                let now = ProcessInfo.processInfo.systemUptime
                let interval = text.isEmpty ? 0.080 : (text.utf8.count < 8192 ? 0.032 : 0.064)
                if firstText || now - last >= interval {
                    try Task.checkCancellation()
                    await progress(text,notes.value)
                    emitted = byteCount
                    last = now
                }
            }
            if !sse {
                guard String(data:data,encoding:.utf8) != nil,
                      let choice = try primary(data,probe),
                      let message = choice["message"] as? [String:Any] else { throw Incomplete.invalid }
                let reason = try End(choice,message)
                let content = message["content"] as? String ?? ""
                guard content.count <= 64000 else { throw URLError(.dataLengthExceedsMaximum) }
                text = content
                byteCount = content.utf8.count
                if reason == .limit { throw Incomplete.limit }
                _ = notes.append(message)
                complete = true
            }
            try Task.checkCancellation()
            guard complete, text.count <= 64000, !text.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty else { throw Incomplete.invalid }
            return (text,notes.value)
        } catch {
            if !Task.isCancelled && byteCount > emitted && text.count <= 64000 && !text.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty {
                await progress(text,nil)
            }
            throw error
        }
    }
}
