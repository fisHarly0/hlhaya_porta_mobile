import Foundation

struct DraftTicket: Equatable {
    let id = UUID()
    let space: UUID
    let chat: UUID
}

struct DraftPreview {
    let ticket: DraftTicket
    let material: DraftMaterial
    func appending(to draft: String,page: Int,range: NSRange?) throws -> String {
        guard material.pages.indices.contains(page) else { throw DraftMaterial.Issue.invalid }
        let text = material.pages[page]
        let choice = range ?? NSRange(location:0,length:text.utf16.count)
        guard choice.location >= 0, choice.location <= text.utf16.count, choice.length > 0,
              choice.length <= text.utf16.count-choice.location, let bounds = Range(choice,in:text)
        else { throw DraftMaterial.Issue.invalid }
        let excerpt = String(text[bounds])
        guard !excerpt.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty else { throw DraftMaterial.Issue.empty }
        let result = draft.isEmpty ? excerpt : draft + "\n\n" + excerpt
        guard result.utf16.count <= 8000 else { throw DraftMaterial.Issue.tooLarge }
        return result
    }
}

@MainActor final class DraftInputs {
    private var current: DraftTicket?
    private let microphone = VoiceDraft()
    func begin(space: UUID,chat: UUID) -> DraftTicket {
        cancel()
        let token = DraftTicket(space:space,chat:chat)
        current = token
        return token
    }
    func contains(_ ticket: DraftTicket,space: UUID,chat: UUID) -> Bool {
        ticket == current && ticket.space == space && ticket.chat == chat
    }
    func read(_ url: URL,ticket: DraftTicket) async throws -> DraftPreview {
        guard current == ticket else { throw CancellationError() }
        let material = try await Task.detached { try DraftMaterial.read(url) }.value
        try Task.checkCancellation()
        guard current == ticket else { throw CancellationError() }
        return DraftPreview(ticket:ticket,material:material)
    }
    func dictate(ticket: DraftTicket,locale: Locale = .current,
                 finish: @escaping (Result<DraftPreview,Error>) -> Void) {
        guard current == ticket else { finish(.failure(CancellationError())); return }
        microphone.begin(locale:locale) { [weak self] result in
            guard self?.current == ticket else { return }
            do {
                let text = try result.get()
                guard text.utf16.count <= 8000 else { throw DraftMaterial.Issue.tooLarge }
                finish(.success(DraftPreview(ticket:ticket,material:try DraftMaterial(text:text))))
            } catch { finish(.failure(error)) }
        }
    }
    func endSpeech() { microphone.end() }
    func cancel() { current = nil; microphone.cancel() }
}
