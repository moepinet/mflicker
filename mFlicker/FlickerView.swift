import SwiftUI
import Metal
import QuartzCore

/// Draws the red dot with one new picture every 1/120 s and passes taps to the session.
struct FlickerView: UIViewRepresentable {
    /// Shows the fixed sequence for a camera instead of a test.
    var isLightCheck = false
    let usual: Double?
    let robot: Double?
    let onProgress: (Int) -> Void
    let onOutcome: (TestSession.Outcome) -> Void

    func makeUIView(context: Context) -> FlickerUIView {
        FlickerUIView(isLightCheck: isLightCheck, usual: usual, robot: robot, onProgress: onProgress, onOutcome: onOutcome)
    }
    func updateUIView(_ view: FlickerUIView, context: Context) {}
    static func dismantleUIView(_ view: FlickerUIView, coordinator: ()) { view.stop() }
}

final class FlickerUIView: UIView, CAMetalDisplayLinkDelegate {
    override class var layerClass: AnyClass { CAMetalLayer.self }
    private var metalLayer: CAMetalLayer { layer as! CAMetalLayer }

    /// Diameter of the dot in points: about 12 mm, which is 1.7 degrees at a distance of 40 cm.
    /// A point is larger on an iPad (132 per inch) than on an iPhone (153 per inch).
    private static let diameter = UIDevice.current.userInterfaceIdiom == .pad ? 62.0 : 72.0

    private let isLightCheck: Bool
    private var checkStart: Double?
    private var checkMisses = 0
    private let usual: Double?
    private let robot: Double?
    private let onProgress: (Int) -> Void
    private let onOutcome: (TestSession.Outcome) -> Void
    private var session: TestSession?
    private var link: CAMetalDisplayLink?
    private var queue: MTLCommandQueue?
    private var pipeline: MTLRenderPipelineState?
    private var lastShown = 0.0
    private var firstIntervals: [Double] = []
    private var paceIsChecked = false

    init(isLightCheck: Bool, usual: Double?, robot: Double?, onProgress: @escaping (Int) -> Void,
         onOutcome: @escaping (TestSession.Outcome) -> Void) {
        self.isLightCheck = isLightCheck
        self.usual = usual
        self.robot = robot
        self.onProgress = onProgress
        self.onOutcome = onOutcome
        super.init(frame: .zero)
        backgroundColor = .black
        isMultipleTouchEnabled = false
        prepareMetal()
    }

    required init?(coder: NSCoder) { fatalError("not used") }

    private func prepareMetal() {
        guard let device = MTLCreateSystemDefaultDevice() else { return }
        metalLayer.device = device
        // Numbers in linear light. The system converts them to the curve of the display.
        metalLayer.pixelFormat = .rgba16Float
        metalLayer.colorspace = CGColorSpace(name: CGColorSpace.extendedLinearDisplayP3)
        metalLayer.framebufferOnly = true
        metalLayer.isOpaque = true
        queue = device.makeCommandQueue()
        let source = """
        #include <metal_stdlib>
        using namespace metal;
        struct Dot { float2 center; float radius; float level; };
        vertex float4 corner(uint i [[vertex_id]]) {
            return float4(i == 1 ? 3.0 : -1.0, i == 2 ? 3.0 : -1.0, 0.0, 1.0);
        }
        fragment float4 color(float4 p [[position]], constant Dot &dot [[buffer(0)]]) {
            float inside = 1.0 - smoothstep(dot.radius - 1.5, dot.radius + 1.5, distance(p.xy, dot.center));
            return float4(dot.level * inside, 0.0, 0.0, 1.0);
        }
        """
        guard let library = try? device.makeLibrary(source: source, options: nil) else { return }
        let description = MTLRenderPipelineDescriptor()
        description.vertexFunction = library.makeFunction(name: "corner")
        description.fragmentFunction = library.makeFunction(name: "color")
        description.colorAttachments[0].pixelFormat = metalLayer.pixelFormat
        pipeline = try? device.makeRenderPipelineState(descriptor: description)
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let scale = window?.screen.scale ?? 3
        metalLayer.contentsScale = scale
        metalLayer.drawableSize = CGSize(width: bounds.width * scale, height: bounds.height * scale)
        if window != nil, link == nil, bounds.width > 0 { start() }
    }

    private func start() {
        guard pipeline != nil else { return onOutcome(.failed(String(localized: "The graphics of this device could not be started."))) }
        if !isLightCheck { session = TestSession(now: CACurrentMediaTime(), usual: usual, robot: robot) }
        session?.onProgress = onProgress
        session?.onOutcome = { [weak self] in self?.end($0) }
        let link = CAMetalDisplayLink(metalLayer: metalLayer)
        let rate = Float(Stimulus.frameRate)
        link.preferredFrameRateRange = CAFrameRateRange(minimum: rate, maximum: rate, preferred: rate)
        link.delegate = self
        link.add(to: .main, forMode: .common)
        self.link = link
    }

    private func end(_ outcome: TestSession.Outcome) {
        stop()
        onOutcome(outcome)
    }

    func stop() {
        link?.invalidate()
        link = nil
        session = nil
    }

    func metalDisplayLink(_ link: CAMetalDisplayLink, needsUpdate update: CAMetalDisplayLink.Update) {
        guard let queue, let pipeline, let buffer = queue.makeCommandBuffer() else { return }
        let time = update.targetPresentationTimestamp
        // Before the sequence for the camera the dot is steady and bright, so that the exposure can be locked on it.
        if let checkStart, time >= checkStart + LightCheck.length {
            return end(.failed(String(localized: "Light check finished. Pictures missed by the display: \(checkMisses).")))
        }
        let level = session?.level(at: time) ?? checkStart.map { LightCheck.level(time: time - $0) ?? 0 } ?? 1
        let pass = MTLRenderPassDescriptor()
        pass.colorAttachments[0].texture = update.drawable.texture
        pass.colorAttachments[0].loadAction = .clear
        pass.colorAttachments[0].clearColor = MTLClearColor(red: 0, green: 0, blue: 0, alpha: 1)
        pass.colorAttachments[0].storeAction = .store
        guard let encoder = buffer.makeRenderCommandEncoder(descriptor: pass) else { return }
        let size = metalLayer.drawableSize
        var dot = (SIMD2<Float>(Float(size.width / 2), Float(size.height / 2)),
                   Float(Self.diameter / 2 * metalLayer.contentsScale), Float(level))
        encoder.setRenderPipelineState(pipeline)
        encoder.setFragmentBytes(&dot, length: MemoryLayout.size(ofValue: dot), index: 0)
        encoder.drawPrimitives(type: .triangle, vertexStart: 0, vertexCount: 3)
        encoder.endEncoding()
        #if !targetEnvironment(simulator)
        update.drawable.addPresentedHandler { [weak self] drawable in
            let time = drawable.presentedTime
            DispatchQueue.main.async { self?.pictureShown(at: time) }
        }
        #endif
        buffer.present(update.drawable)
        buffer.commit()
    }

    /// Compares the times at which the pictures really appeared.
    private func pictureShown(at time: Double) {
        guard time > 0, link != nil else { return }
        defer { lastShown = time }
        guard lastShown > 0 else { return }
        let interval = time - lastShown
        if !paceIsChecked {
            firstIntervals.append(interval)
            // The first second does not count: the display needs a moment to reach its full pace.
            guard firstIntervals.count == 240 else { return }
            paceIsChecked = true
            let median = firstIntervals.suffix(120).sorted()[60]
            if median > 1.1 / Stimulus.frameRate, robot == nil {
                end(.failed(String(localized: "This display runs at \(Int((1 / median).rounded())) Hz instead of 120 Hz. Turn off Low Power Mode, and turn off Limit Frame Rate under Accessibility > Motion.")))
            }
        } else if interval > 1.5 / Stimulus.frameRate, robot == nil {
            if checkStart.map({ time >= $0 }) ?? false { checkMisses += 1 }
            session?.pictureMissed(at: time)
        }
    }

    override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent?) {
        guard let touch = touches.first else { return }
        if isLightCheck {
            // The first tap starts the sequence after one dark second, the second tap stops it.
            if checkStart != nil { end(.failed(String(localized: "Light check stopped."))) } else if paceIsChecked { checkStart = touch.timestamp + 1 }
        }
        session?.tap(at: touch.timestamp)
    }
}
