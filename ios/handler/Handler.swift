// Safari needs this class to load the extension. It gives nothing and takes nothing: the extension never talks to the app.
import Foundation

final class Handler: NSObject, NSExtensionRequestHandling {
    func beginRequest(with context: NSExtensionContext) {
        context.completeRequest(returningItems: nil, completionHandler: nil)
    }
}
