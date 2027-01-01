import MessageUI
import SwiftUI

/// Optional: the user sends the results to the developer as a normal mail from their own account.
/// The app only fills in the mail. It sends nothing by itself.
enum Mail {
    static let address = "mflicker@moepi.net"

    /// A random ID for this installation, made at the first start and kept in updates. It says nothing about the person or the
    /// phone; with it, several mails can be put together. Deleting the app deletes the ID.
    static var appID: String {
        let key = "appID"
        if let id = UserDefaults.standard.string(forKey: key) { return id }
        let letters = Array("23456789ABCDEFGHJKLMNPQRSTUVWXYZ")
        let id = (0..<3).map { _ in String((0..<4).map { _ in letters.randomElement()! }) }.joined(separator: "-")
        UserDefaults.standard.set(id, forKey: key)
        return id
    }

    static var version: String { Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "?" }

    /// For example "iPhone18,1". Values from different displays cannot be compared, so the model belongs to them.
    static var model: String {
        var info = utsname()
        uname(&info)
        return withUnsafeBytes(of: &info.machine) { String(decoding: $0.prefix { $0 != 0 }, as: UTF8.self) }
    }

    static var text: String {
        String(localized: "App ID: \(appID)\nmFlicker \(version), \(model), iOS \(UIDevice.current.systemVersion)\n\nThe attached file mflicker-\(appID).csv has one line per test: date and time, value in Hz, uncertainty, reaction time, taps without flicker, clear flickers missed, repeated flickers, and the frequency of every flicker with y (seen) or n (not seen).\n\nI agree that the developer uses it to check and improve the test.\n")
    }
}

/// Says what is in the mail and who gets it, before the mail opens.
struct SendResultsView: View {
    let file: URL
    let count: Int

    @Environment(\.dismiss) private var dismiss
    @State private var showsMail = false
    @State private var isSent = false

    var body: some View {
        NavigationStack {
            List {
                Section("Optional") {
                    Text("The app works the same if you never do this. Nothing is sent until you tap Send in the mail yourself, and only this one mail is sent.")
                }
                Section("The mail contains") {
                    Text(count == 1 ? "your test with date, time, value, and answers" : "all \(count) tests with date, time, value, and answers")
                    LabeledContent("Random app ID", value: Mail.appID)
                    LabeledContent("Phone and app", value: "\(Mail.model), \(Mail.version)")
                    Text("your mail address, because you are the sender")
                }
                Section("Who gets it, and what for") {
                    Text("Stephan Günther, the developer (\(Mail.address)). He uses the results only to check and improve the test. He does not pass them on, and he deletes them if you ask him by mail.")
                }
                Section {
                    if isSent {
                        Label("Handed over to Mail. Thank you!", systemImage: "checkmark.circle").foregroundStyle(.green)
                    } else if MFMailComposeViewController.canSendMail() {
                        Button("I agree, open the mail") { showsMail = true }
                    } else {
                        Text("No mail account is set up in the Mail app. You can use the share button on the first page instead.")
                    }
                }
            }
            .navigationTitle("Send Results")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Close") { dismiss() } } }
            .sheet(isPresented: $showsMail) {
                MailView(file: file) { sent in showsMail = false; isSent = sent }.ignoresSafeArea()
            }
        }
    }
}

private struct MailView: UIViewControllerRepresentable {
    let file: URL
    let onEnd: (Bool) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(onEnd: onEnd) }

    func makeUIViewController(context: Context) -> MFMailComposeViewController {
        let mail = MFMailComposeViewController()
        mail.mailComposeDelegate = context.coordinator
        mail.setToRecipients([Mail.address])
        mail.setSubject("mFlicker \(Mail.appID)")
        mail.setMessageBody(Mail.text, isHTML: false)
        if let data = try? Data(contentsOf: file) {
            mail.addAttachmentData(data, mimeType: "text/csv", fileName: "mflicker-\(Mail.appID).csv")
        }
        return mail
    }

    func updateUIViewController(_ controller: MFMailComposeViewController, context: Context) {}

    final class Coordinator: NSObject, MFMailComposeViewControllerDelegate {
        let onEnd: (Bool) -> Void
        init(onEnd: @escaping (Bool) -> Void) { self.onEnd = onEnd }

        func mailComposeController(_ controller: MFMailComposeViewController, didFinishWith result: MFMailComposeResult, error: Error?) {
            onEnd(result == .sent)
        }
    }
}
