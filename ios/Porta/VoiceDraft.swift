import Foundation
import Speech
import AVFAudio
import UIKit

/// 仅在用户主动听写时申请权限。离线能力不可用时交还控制，不降级到云端识别。
@MainActor final class VoiceDraft {
    private var id: UUID?
    private var engine: AVAudioEngine?
    private var recognizer: SFSpeechRecognizer?
    private var request: SFSpeechAudioBufferRecognitionRequest?
    private var task: SFSpeechRecognitionTask?
    private var result: ((Result<String,Error>) -> Void)?
    private var limit: Task<Void,Never>?
    private var observers: [NSObjectProtocol] = []
    private var active = false
    private var tapped = false

    func begin(locale: Locale,completion: @escaping (Result<String,Error>) -> Void) {
        cancel()
        guard let recognizer = SFSpeechRecognizer(locale:locale), recognizer.supportsOnDeviceRecognition
        else { completion(.failure(DraftMaterial.Issue.unavailable)); return }
        let token = UUID()
        id = token
        result = completion
        self.recognizer = recognizer
        SFSpeechRecognizer.requestAuthorization { [weak self] status in
            Task { @MainActor in
                guard let self, self.id == token else { return }
                guard status == .authorized else { self.finish(.failure(DraftMaterial.Issue.unavailable)); return }
                AVAudioApplication.requestRecordPermission { [weak self] allowed in
                    Task { @MainActor in
                        guard let self, self.id == token else { return }
                        guard allowed, UIApplication.shared.applicationState == .active else {
                            self.finish(.failure(DraftMaterial.Issue.unavailable))
                            return
                        }
                        do { try self.start(token) }
                        catch { self.finish(.failure(error)) }
                    }
                }
            }
        }
    }
    private func start(_ token: UUID) throws {
        guard let recognizer, recognizer.isAvailable else { throw DraftMaterial.Issue.unavailable }
        let session = AVAudioSession.sharedInstance()
        try session.setCategory(.record,mode:.measurement)
        try session.setActive(true)
        active = true
        let audio = AVAudioEngine()
        engine = audio
        let input = audio.inputNode
        let format = input.outputFormat(forBus:0)
        guard format.sampleRate > 0, format.channelCount > 0 else { throw DraftMaterial.Issue.unavailable }
        let capture = SFSpeechAudioBufferRecognitionRequest()
        request = capture
        capture.requiresOnDeviceRecognition = true
        capture.shouldReportPartialResults = false
        task = recognizer.recognitionTask(with:capture) { [weak self] recognized,error in
            let text = recognized?.isFinal == true ? recognized?.bestTranscription.formattedString : nil
            Task { @MainActor in
                guard let self, self.id == token else { return }
                if let text { self.finish(.success(text)) }
                else if let error { self.finish(.failure(error)) }
            }
        }
        input.installTap(onBus:0,bufferSize:1024,format:format) { buffer,_ in capture.append(buffer) }
        tapped = true
        audio.prepare()
        try audio.start()
        for name in [UIApplication.didEnterBackgroundNotification,AVAudioSession.interruptionNotification] {
            observers.append(NotificationCenter.default.addObserver(forName:name,object:nil,queue:.main) { [weak self] _ in
                Task { @MainActor in
                    if self?.id == token { self?.finish(.failure(CancellationError())) }
                }
            })
        }
        limit = Task { [weak self] in
            do { try await Task.sleep(for:.seconds(60)) } catch { return }
            if self?.id == token { self?.end() }
        }
    }
    private func stopAudio() {
        engine?.stop()
        if tapped { engine?.inputNode.removeTap(onBus:0); tapped = false }
        engine = nil
        request?.endAudio()
        request = nil
        if active {
            try? AVAudioSession.sharedInstance().setActive(false,options:.notifyOthersOnDeactivation)
            active = false
        }
    }
    func end() {
        guard let token = id else { return }
        guard request != nil else { cancel(); return }
        stopAudio()
        limit?.cancel()
        limit = Task { [weak self] in
            do { try await Task.sleep(for:.seconds(8)) } catch { return }
            if self?.id == token { self?.finish(.failure(DraftMaterial.Issue.unavailable)) }
        }
    }
    private func finish(_ resolved: Result<String,Error>) {
        let callback = result
        cancel()
        callback?(resolved)
    }
    func cancel() {
        id = nil
        result = nil
        limit?.cancel()
        limit = nil
        stopAudio()
        task?.cancel()
        task = nil
        recognizer = nil
        for observer in observers { NotificationCenter.default.removeObserver(observer) }
        observers.removeAll()
    }
}
