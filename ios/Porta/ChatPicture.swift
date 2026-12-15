import SwiftUI
import PhotosUI
import CoreTransferable
import UniformTypeIdentifiers
import ImageIO

struct ChatPicture: Transferable {
    let jpeg: Data
    static var transferRepresentation: some TransferRepresentation {
        FileRepresentation(importedContentType:.image) { file in
            try load(file.file)
        }
    }
    private static func load(_ url: URL) throws -> ChatPicture {
        let input = try FileHandle(forReadingFrom:url)
        defer { try? input.close() }
        let limit = 12 * 1024 * 1024
        guard let bytes = try input.read(upToCount:limit+1), bytes.count <= limit,
              let source = CGImageSourceCreateWithData(bytes as CFData,nil),
              let properties = CGImageSourceCopyPropertiesAtIndex(source,0,nil) as? [CFString:Any],
              let w = properties[kCGImagePropertyPixelWidth] as? Int,
              let h = properties[kCGImagePropertyPixelHeight] as? Int,
              (1...32768).contains(w), (1...32768).contains(h), w*h <= 64_000_000
        else { throw CocoaError(.fileReadCorruptFile) }
        let options: [CFString:Any] = [
            kCGImageSourceCreateThumbnailFromImageAlways:true,
            kCGImageSourceThumbnailMaxPixelSize:1600,
            kCGImageSourceCreateThumbnailWithTransform:true
        ]
        let output = NSMutableData()
        guard let bitmap = CGImageSourceCreateThumbnailAtIndex(source,0,options as CFDictionary),
              let writer = CGImageDestinationCreateWithData(output,UTType.jpeg.identifier as CFString,1,nil)
        else { throw CocoaError(.fileReadCorruptFile) }
        let encoding: [CFString:Any] = [kCGImageDestinationLossyCompressionQuality:0.84]
        CGImageDestinationAddImage(writer,bitmap,encoding as CFDictionary)
        guard CGImageDestinationFinalize(writer), output.length <= 2_097_152 else {
            throw CocoaError(.fileReadTooLarge)
        }
        return ChatPicture(jpeg:output as Data)
    }
}

struct PhotoControls: View {
    @Binding var choosing: Bool
    @EnvironmentObject var store: ChatStore
    @State private var selection: PhotosPickerItem?

    var body: some View {
        HStack {
            if store.loadingPhoto != nil {
                ProgressView("正在处理图片")
            } else if let picture = store.picture, store.pending == nil,
                      let image = UIImage(data:picture.jpeg) {
                Image(uiImage:image).resizable().scaledToFill().frame(width:48,height:48)
                    .clipShape(RoundedRectangle(cornerRadius:10)).accessibilityLabel("待发送图片")
                Text("仅随这条消息发送，请输入问题").foregroundStyle(.secondary)
                Spacer()
                Button("移除") { store.discardPhoto() }.frame(minHeight:44)
            }
        }
        .font(.footnote).padding(.horizontal,20)
        .photosPicker(isPresented:$choosing,selection:$selection,matching:.images,preferredItemEncoding:.current)
        .onChange(of:selection) { _, item in
            guard let item, store.pending == nil else { return }
            selection = nil
            let token = UUID()
            store.loadingPhoto = token
            Task {
                let photo = try? await item.loadTransferable(type:ChatPicture.self)
                guard store.loadingPhoto == token else { return }
                store.loadingPhoto = nil
                if let photo { store.picture = photo; store.error = "" }
                else { store.error = "图片读取失败，请换一张 12 MB 以内的图片。" }
            }
        }
    }
}
