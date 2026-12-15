import Foundation
import Security

struct Service: Codable {
    var base = ""
    var key = ""
    var model = ""

    func endpoint() throws -> URL {
        guard var parts = URLComponents(string:base), parts.scheme?.lowercased() == "https",
              let host = parts.host, !host.isEmpty, parts.user == nil, parts.password == nil,
              parts.query == nil, parts.fragment == nil, !model.isEmpty, model.count <= 160,
              !key.isEmpty, key.utf8.count <= 1024, key.utf8.allSatisfy({ (33...126).contains($0) }) else {
            throw URLError(.badURL)
        }
        while parts.path.hasSuffix("/") { parts.path.removeLast() }
        if !parts.path.hasSuffix("/v1") { parts.path += "/v1" }
        parts.path += "/chat/completions"
        guard let url = parts.url else { throw URLError(.badURL) }
        return url
    }

    private static var query: [String:Any] {
        [kSecClass as String:kSecClassGenericPassword,
         kSecAttrService as String:"com.hlhaya.porta.mobile",
         kSecAttrAccount as String:"chat"]
    }

    static func read() throws -> Self {
        var match = query
        match[kSecReturnData as String] = true
        var item: CFTypeRef?
        let status = SecItemCopyMatching(match as CFDictionary,&item)
        if status == errSecItemNotFound { return Service() }
        guard status == errSecSuccess, let data = item as? Data else { throw CocoaError(.fileReadNoPermission) }
        return try JSONDecoder().decode(Self.self,from:data)
    }

    func write() throws {
        _ = try endpoint()
        let fields: [String:Any] = [
            kSecAttrAccessible as String:kSecAttrAccessibleWhenUnlockedThisDeviceOnly,
            kSecValueData as String:try JSONEncoder().encode(self)
        ]
        var status = SecItemUpdate(Self.query as CFDictionary,fields as CFDictionary)
        if status == errSecItemNotFound {
            let payload = Self.query.merging(fields) { _,v in v }
            status = SecItemAdd(payload as CFDictionary,nil)
        }
        guard status == errSecSuccess else { throw CocoaError(.fileWriteNoPermission) }
    }

    static func clear() throws {
        let status = SecItemDelete(query as CFDictionary)
        guard status == errSecSuccess || status == errSecItemNotFound else {
            throw CocoaError(.fileWriteNoPermission)
        }
    }
}

final class NoRedirect: NSObject, URLSessionTaskDelegate {
    func urlSession(_ session: URLSession, task: URLSessionTask,
                    willPerformHTTPRedirection response: HTTPURLResponse, newRequest request: URLRequest,
                    completionHandler: @escaping (URLRequest?) -> Void) {
        completionHandler(nil)
    }
}
