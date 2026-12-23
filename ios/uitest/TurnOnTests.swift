// Turns the extension on the way a person does: in Settings. Leaves a picture and the list of elements after each step.
import XCTest

final class TurnOnTests: XCTestCase {
    private let settings = XCUIApplication(bundleIdentifier: "com.apple.Preferences")

    override func setUp() { continueAfterFailure = false }

    private func note(_ name: String) {
        let picture = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        picture.name = name
        picture.lifetime = .keepAlways
        add(picture)
        print("=== \(name)\n\(settings.debugDescription)\n===")
    }

    /// Scrolls until something with this label can be tapped, then taps it.
    private func open(_ label: String) {
        let wanted = settings.descendants(matching: .any).matching(NSPredicate(format: "label ==[c] %@ OR label BEGINSWITH[c] %@", label, label + ","))
        for _ in 0..<14 {
            if let hit = wanted.allElementsBoundByIndex.first(where: { $0.exists && $0.isHittable && $0.elementType != .navigationBar }) {
                hit.tap()
                sleep(2)
                note("after \(label)")
                return
            }
            settings.swipeUp()
        }
        note("not found \(label)")
        XCTFail("not found: \(label)")
    }

    func testTurnOn() {
        settings.launch()
        sleep(2)
        note("start")
        open("Apps")
        open("Safari")
        open("Extensions")
        open("Devil on a Leash")
        let allow = settings.switches.firstMatch
        XCTAssertTrue(allow.waitForExistence(timeout: 10))
        if allow.value as? String != "1" { allow.switches.firstMatch.exists ? allow.switches.firstMatch.tap() : allow.tap() }
        sleep(2)
        note("switch")
        XCTAssertEqual(settings.switches.firstMatch.value as? String, "1")
        let site = settings.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS[c] 'instagram.com'"))
        for _ in 0..<4 where !(site.firstMatch.exists && site.firstMatch.isHittable) { settings.swipeUp() }
        site.firstMatch.tap()
        sleep(2)
        note("site")
        settings.descendants(matching: .any).matching(NSPredicate(format: "label ==[c] 'Allow'")).firstMatch.tap()
        sleep(1)
        note("done")
    }
}
