// macOS 窗口外观与材质原生桥：侧栏系统材质、外观切换、红绿灯定位与标题栏拖动区域。
// 所有 AppKit 调用投递到主线程；JNI 入口运行在 JVM 线程，统一包裹 @autoreleasepool 防止对象泄漏。
#import <Cocoa/Cocoa.h>
#import <CoreGraphics/CoreGraphics.h>
#import <QuartzCore/QuartzCore.h>
#import <ServiceManagement/ServiceManagement.h>
#import <UserNotifications/UserNotifications.h>
#include <jni.h>
#include <math.h>
#include <pthread.h>
#include <stdatomic.h>
#include <sys/time.h>
#include <sys/sysctl.h>
#include <mach/mach.h>

#define JFN(name) Java_com_promenar_infinity_desktop_nativebridge_MacChromeBridge_##name

static NSString *toNs(JNIEnv *env, jstring s) {
    if (!s) return @"";
    const jchar *chars = (*env)->GetStringChars(env, s, NULL);
    if (!chars) return @"";
    NSString *r = [[NSString alloc] initWithCharacters:chars length:(NSUInteger)(*env)->GetStringLength(env, s)];
    (*env)->ReleaseStringChars(env, s, chars);
    return r;
}

@interface ChromeBackdrop : NSView
@end
@implementation ChromeBackdrop
- (NSView *)hitTest:(NSPoint)point { return nil; }
@end

@interface ChromeMaterial : NSVisualEffectView
@end
@implementation ChromeMaterial
- (NSView *)hitTest:(NSPoint)point { return nil; }
@end

static NSString *const kScreensaverWindowTitle = @"Infinity Deck Screensaver";

static NSWindow *findWindow(NSString *title) {
    NSWindow *fallbackAwt = nil;
    for (NSWindow *w in NSApp.windows) {
        if ([w.title isEqualToString:kScreensaverWindowTitle] && ![title isEqualToString:kScreensaverWindowTitle]) {
            continue;
        }
        if ([w.title isEqualToString:title]) return w;
        if (!fallbackAwt && w.level == NSNormalWindowLevel &&
            [NSStringFromClass(w.class) containsString:@"AWTWindow"]) {
            fallbackAwt = w;
        }
    }
    return fallbackAwt;
}

static NSWindow *findExactWindowByTitle(NSString *title) {
    if (!title.length) return nil;
    for (NSWindow *w in NSApp.windows) {
        if ([w.title isEqualToString:title]) return w;
    }
    return nil;
}

static __weak NSWindow *gWin;
static NSVisualEffectView *gFx;
static NSView *gBase;
static NSColor *gBaseColor;
static NSArray<NSValue *> *gDragRects;
static NSArray<NSValue *> *gNoDragRects;
static id gMouseMonitor;
static NSArray *gWindowObservers;
static id gWorkspaceObserver;
static CGFloat gLastRadius = -1;
static BOOL gDragging;
static BOOL gPendingDrag;
static NSPoint gPendingDragStart;
static double gMatX = 0, gMatY = 0, gMatW = 0, gMatH = 0, gMatRadius = 0;
static BOOL gMatRequestedVisible = NO;
static _Atomic BOOL gChromeInstalled = NO;
static _Atomic BOOL gMaterialActive = NO;

static NSImage *roundedMask(CGFloat r) {
    if (r <= 0) return nil;
    CGFloat d = r * 2 + 1;
    NSImage *img = [NSImage imageWithSize:NSMakeSize(d, d) flipped:NO drawingHandler:^BOOL(NSRect rect) {
        [NSColor.blackColor setFill];
        [[NSBezierPath bezierPathWithRoundedRect:rect xRadius:r yRadius:r] fill];
        return YES;
    }];
    img.capInsets = NSEdgeInsetsMake(r, r, r, r);
    img.resizingMode = NSImageResizingModeStretch;
    return img;
}

static BOOL pointInRects(NSPoint p, NSArray<NSValue *> *rects) {
    for (NSValue *value in rects) {
        if (NSPointInRect(p, value.rectValue)) return YES;
    }
    return NO;
}

static NSEvent *handleMouseEvent(NSEvent *event) {
    NSWindow *w = gWin;
    if (!w || event.window != w) {
        if (event.type == NSEventTypeLeftMouseUp) gPendingDrag = NO;
        return event;
    }
    if (event.type == NSEventTypeLeftMouseUp) {
        gPendingDrag = NO;
        return event;
    }
    if (gDragging || !gDragRects.count || (w.styleMask & NSWindowStyleMaskFullScreen)) {
        gPendingDrag = NO;
        return event;
    }
    NSPoint p = [w.contentView convertPoint:event.locationInWindow fromView:nil];
    NSPoint top = NSMakePoint(p.x, w.contentView.isFlipped ? p.y : NSHeight(w.contentView.bounds) - p.y);

    if (event.type == NSEventTypeLeftMouseDown) {
        gPendingDrag = NO;
        if (pointInRects(top, gNoDragRects) || !pointInRects(top, gDragRects)) return event;
        if (event.clickCount == 2) {
            NSString *action = [NSUserDefaults.standardUserDefaults stringForKey:@"AppleActionOnDoubleClick"];
            if ([action isEqualToString:@"Minimize"]) [w performMiniaturize:nil];
            else if (![action isEqualToString:@"None"]) [w performZoom:nil];
            return nil;
        }
        // 单击不拦截 NSLeftMouseDown，保证即便未来页面在顶部新增按钮或输入框也永不吞点击；
        // 仅当指针实际拖动超过 4pt 阈值时才交由系统执行原生窗口拖动。
        gPendingDrag = YES;
        gPendingDragStart = top;
        return event;
    }

    if (event.type == NSEventTypeLeftMouseDragged && gPendingDrag) {
        if (hypot(top.x - gPendingDragStart.x, top.y - gPendingDragStart.y) < 4.0) return event;
        gPendingDrag = NO;
        gDragging = YES;
        @try {
            [w performWindowDragWithEvent:event];
        } @finally {
            gDragging = NO;
        }
        return nil;
    }

    return event;
}

static CGFloat gLightsX = -1, gLightsY = -1;

static void layoutLights(NSWindow *w) {
    if (!w || gLightsX < 0 || (w.styleMask & NSWindowStyleMaskFullScreen)) return;
    NSButton *b[3] = {
        [w standardWindowButton:NSWindowCloseButton],
        [w standardWindowButton:NSWindowMiniaturizeButton],
        [w standardWindowButton:NSWindowZoomButton],
    };
    if (!b[0] || !b[1] || !b[2]) return;
    CGFloat spacing = NSMinX(b[1].frame) - NSMinX(b[0].frame);
    NSView *bar = b[0].superview;
    if (!bar) return;
    CGFloat h = NSHeight(b[0].frame);
    CGFloat yInBar = bar.isFlipped ? gLightsY : NSHeight(bar.bounds) - gLightsY - h;
    for (int i = 0; i < 3; i++) [b[i] setFrameOrigin:NSMakePoint(gLightsX + i * spacing, yInBar)];
}

static NSColor *effectiveOpaqueBaseColor(void) {
    if (gBaseColor) return gBaseColor;
    NSAppearanceName best = [NSApp.effectiveAppearance bestMatchFromAppearancesWithNames:@[
        NSAppearanceNameDarkAqua,
        NSAppearanceNameAqua,
    ]];
    if ([best isEqualToString:NSAppearanceNameAqua]) {
        return [NSColor colorWithSRGBRed:0.961 green:0.965 blue:0.973 alpha:1.0];
    }
    return [NSColor colorWithSRGBRed:0.039 green:0.039 blue:0.047 alpha:1.0];
}

static void syncChromeLayout(NSWindow *w, BOOL forceBackdropRefresh) {
    if (!w || !w.contentView) {
        atomic_store(&gMaterialActive, NO);
        return;
    }
    NSView *content = w.contentView;
    content.wantsLayer = YES;
    NSColor *opaqueColor = effectiveOpaqueBaseColor();

    if (!gBase) {
        gBase = [[ChromeBackdrop alloc] initWithFrame:content.bounds];
        gBase.wantsLayer = YES;
        gBase.autoresizingMask = NSViewWidthSizable | NSViewHeightSizable;
    }
    if (gBase.superview != content) {
        [gBase removeFromSuperview];
        [content addSubview:gBase positioned:NSWindowBelow relativeTo:nil];
    }
    if (!gFx) {
        gFx = [[ChromeMaterial alloc] initWithFrame:NSZeroRect];
        gFx.material = NSVisualEffectMaterialSidebar;
        gFx.blendingMode = NSVisualEffectBlendingModeBehindWindow;
        gFx.state = NSVisualEffectStateFollowsWindowActiveState;
        gFx.wantsLayer = YES;
        gFx.autoresizingMask = NSViewHeightSizable;
        gFx.hidden = YES;
    }
    if (gFx.superview != content) {
        [gFx removeFromSuperview];
        [content addSubview:gFx positioned:NSWindowAbove relativeTo:gBase];
    }

    BOOL reduceTransparency = NSWorkspace.sharedWorkspace.accessibilityDisplayShouldReduceTransparency;
    BOOL validRect = isfinite(gMatX) && isfinite(gMatY) && isfinite(gMatW) && isfinite(gMatH) && isfinite(gMatRadius)
        && gMatW > 0.0 && gMatH > 0.0;
    BOOL shouldShowGlass = gMatRequestedVisible && validRect && !reduceTransparency;

    [CATransaction begin];
    [CATransaction setDisableActions:YES];

    gBase.layer.backgroundColor = opaqueColor.CGColor;
    gBase.layer.opaque = YES;
    gBase.layer.zPosition = -2;
    gFx.layer.zPosition = -1;

    // Skiko/AWT 可能在切屏、全屏、隐藏重显或缩放变化后重建 CAMetalLayer，每次同步都重申非不透明与层级顺序。
    for (CALayer *l in content.layer.sublayers) {
        if (l == gBase.layer || l == gFx.layer) continue;
        l.opaque = NO;
        if (l.zPosition < 0) l.zPosition = 0;
    }

    NSRect bounds = content.bounds;
    if (shouldShowGlass) {
        w.opaque = NO;
        w.backgroundColor = NSColor.clearColor;
        content.layer.opaque = NO;
        content.layer.backgroundColor = NSColor.clearColor.CGColor;

        CGFloat fxWidth = fmin(gMatW, NSWidth(bounds));
        CGFloat fxHeight = fmin(gMatH, NSHeight(bounds));
        if (fxHeight <= 0) fxHeight = NSHeight(bounds);
        // 左侧全高导航轨在窗口实时缩放瞬间直接贴齐内容区高度，避免 Compose 布局异步回传前出现短暂露底缝隙。
        if (gMatX <= 1.0 && gMatY <= 1.0 && fabs(gMatH - NSHeight(bounds)) <= 64.0) {
            fxHeight = NSHeight(bounds);
        }
        CGFloat fxY = content.isFlipped ? gMatY : (NSHeight(bounds) - gMatY - fxHeight);
        NSRect fxFrame = NSMakeRect(gMatX, fxY, fxWidth, fxHeight);
        gFx.frame = fxFrame;
        if (gMatRadius != gLastRadius) {
            gFx.maskImage = roundedMask(gMatRadius);
            gLastRadius = gMatRadius;
        }
        gFx.material = NSVisualEffectMaterialSidebar;
        gFx.blendingMode = NSVisualEffectBlendingModeBehindWindow;
        gFx.state = NSVisualEffectStateFollowsWindowActiveState;
        gFx.hidden = NO;

        // 关键修复：不透明底板 gBase 仅覆盖毛玻璃右侧的内容区，绝不压在 BehindWindow NSVisualEffectView 下方互搏。
        CGFloat rightX = NSMaxX(fxFrame);
        CGFloat rightW = fmax(0.0, NSWidth(bounds) - rightX);
        gBase.frame = NSMakeRect(rightX, 0.0, rightW, NSHeight(bounds));

        if (forceBackdropRefresh) {
            // 窗口从 orderOut 恢复、切外观或切屏后强制 WindowServer 重新绑定后窗 CABackdropLayer。
            gFx.blendingMode = NSVisualEffectBlendingModeWithinWindow;
            gFx.blendingMode = NSVisualEffectBlendingModeBehindWindow;
            gFx.needsDisplay = YES;
        }
        atomic_store(&gMaterialActive, YES);
    } else {
        gFx.hidden = YES;
        gBase.frame = bounds;
        w.opaque = YES;
        w.backgroundColor = opaqueColor;
        content.layer.opaque = NO;
        content.layer.backgroundColor = NSColor.clearColor.CGColor;
        atomic_store(&gMaterialActive, NO);
    }

    [CATransaction commit];
}

static void detach(void) {
    NSWindow *oldWin = gWin;
    if (gMouseMonitor) [NSEvent removeMonitor:gMouseMonitor];
    gMouseMonitor = nil;
    for (id observer in gWindowObservers) [NSNotificationCenter.defaultCenter removeObserver:observer];
    gWindowObservers = nil;
    if (gWorkspaceObserver) {
        [NSWorkspace.sharedWorkspace.notificationCenter removeObserver:gWorkspaceObserver];
        gWorkspaceObserver = nil;
    }
    [gFx removeFromSuperview];
    [gBase removeFromSuperview];
    if (oldWin) {
        oldWin.opaque = YES;
        oldWin.backgroundColor = effectiveOpaqueBaseColor();
    }
    gFx = nil;
    gBase = nil;
    gWin = nil;
    gLastRadius = -1;
    gDragRects = nil;
    gNoDragRects = nil;
    gPendingDrag = NO;
    atomic_store(&gChromeInstalled, NO);
    atomic_store(&gMaterialActive, NO);
}

static void installOnWindow(NSString *title) {
    NSWindow *w = findWindow(title);
    if (!w || !w.contentView) return;
    if (gWin == w && gFx && gBase && gFx.superview == w.contentView && gBase.superview == w.contentView) {
        atomic_store(&gChromeInstalled, YES);
        syncChromeLayout(w, YES);
        layoutLights(w);
        return;
    }
    if (gWin || gWindowObservers) detach();
    gWin = w;
    w.titleVisibility = NSWindowTitleHidden;
    w.titlebarAppearsTransparent = YES;
    w.styleMask |= NSWindowStyleMaskFullSizeContentView;
    w.movableByWindowBackground = NO;

    NSEventMask dragMask = NSEventMaskLeftMouseDown | NSEventMaskLeftMouseDragged | NSEventMaskLeftMouseUp;
    gMouseMonitor = [NSEvent addLocalMonitorForEventsMatchingMask:dragMask
                                                         handler:^NSEvent *(NSEvent *event) {
        return handleMouseEvent(event);
    }];
    NSNotificationCenter *center = NSNotificationCenter.defaultCenter;
    NSMutableArray *observers = [NSMutableArray array];
    for (NSNotificationName name in @[NSWindowDidResizeNotification, NSWindowDidEndLiveResizeNotification,
                                       NSWindowDidBecomeKeyNotification, NSWindowDidResignKeyNotification,
                                       NSWindowDidChangeScreenNotification, NSWindowDidChangeBackingPropertiesNotification,
                                       NSWindowDidExitFullScreenNotification, NSWindowDidDeminiaturizeNotification]) {
        BOOL needsRefresh = [name isEqualToString:NSWindowDidBecomeKeyNotification] ||
            [name isEqualToString:NSWindowDidChangeScreenNotification] ||
            [name isEqualToString:NSWindowDidChangeBackingPropertiesNotification] ||
            [name isEqualToString:NSWindowDidExitFullScreenNotification] ||
            [name isEqualToString:NSWindowDidDeminiaturizeNotification];
        [observers addObject:[center addObserverForName:name object:w queue:nil usingBlock:^(NSNotification *note) {
            if (note.object == gWin) {
                layoutLights(gWin);
                syncChromeLayout(gWin, needsRefresh);
            }
        }]];
    }
    [observers addObject:[center addObserverForName:NSWindowWillCloseNotification object:w queue:nil
                                       usingBlock:^(NSNotification *note) {
        if (note.object == gWin) detach();
    }]];
    gWindowObservers = observers;
    gWorkspaceObserver = [NSWorkspace.sharedWorkspace.notificationCenter
        addObserverForName:NSWorkspaceAccessibilityDisplayOptionsDidChangeNotification
                    object:nil
                     queue:NSOperationQueue.mainQueue
                usingBlock:^(NSNotification *note) {
        if (gWin) syncChromeLayout(gWin, YES);
    }];
    atomic_store(&gChromeInstalled, YES);
    syncChromeLayout(w, YES);
    layoutLights(w);
}

JNIEXPORT void JNICALL JFN(setTrafficLights)(JNIEnv *env, jclass cls, jdouble x, jdouble y) {
    @autoreleasepool {
        dispatch_async(dispatch_get_main_queue(), ^{
            gLightsX = x; gLightsY = y;
            layoutLights(gWin);
        });
    }
}

JNIEXPORT void JNICALL JFN(install)(JNIEnv *env, jclass cls, jstring title) {
    @autoreleasepool {
        NSString *t = toNs(env, title);
        dispatch_async(dispatch_get_main_queue(), ^{
            installOnWindow(t);
        });
    }
}

JNIEXPORT void JNICALL JFN(refreshChrome)(JNIEnv *env, jclass cls, jstring title) {
    @autoreleasepool {
        NSString *t = toNs(env, title);
        dispatch_async(dispatch_get_main_queue(), ^{
            installOnWindow(t);
        });
    }
}

JNIEXPORT jboolean JNICALL JFN(isMaterialActive)(JNIEnv *env, jclass cls) {
    return (atomic_load(&gChromeInstalled) && atomic_load(&gMaterialActive)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL JFN(systemReduceTransparency)(JNIEnv *env, jclass cls) {
    @autoreleasepool {
        return NSWorkspace.sharedWorkspace.accessibilityDisplayShouldReduceTransparency ? JNI_TRUE : JNI_FALSE;
    }
}

JNIEXPORT void JNICALL JFN(setMaterialRect)(JNIEnv *env, jclass cls, jdouble x, jdouble y, jdouble wd, jdouble ht, jdouble radius, jboolean visible) {
    @autoreleasepool {
        dispatch_async(dispatch_get_main_queue(), ^{
            gMatX = x;
            gMatY = y;
            gMatW = wd;
            gMatH = ht;
            gMatRadius = radius;
            gMatRequestedVisible = (visible == JNI_TRUE);
            if (gWin) {
                syncChromeLayout(gWin, NO);
            } else {
                atomic_store(&gMaterialActive, NO);
            }
        });
    }
}

JNIEXPORT void JNICALL JFN(setBaseColor)(JNIEnv *env, jclass cls, jint argb) {
    @autoreleasepool {
        dispatch_async(dispatch_get_main_queue(), ^{
            gBaseColor = [NSColor colorWithSRGBRed:((argb >> 16) & 0xFF) / 255.0 green:((argb >> 8) & 0xFF) / 255.0 blue:(argb & 0xFF) / 255.0 alpha:1];
            if (gWin) {
                syncChromeLayout(gWin, NO);
            }
        });
    }
}

JNIEXPORT void JNICALL JFN(setAppearance)(JNIEnv *env, jclass cls, jint mode) {
    @autoreleasepool {
        dispatch_async(dispatch_get_main_queue(), ^{
            NSApp.appearance = mode == 1 ? [NSAppearance appearanceNamed:NSAppearanceNameAqua]
                             : mode == 2 ? [NSAppearance appearanceNamed:NSAppearanceNameDarkAqua] : nil;
            if (gWin) {
                syncChromeLayout(gWin, YES);
            }
        });
    }
}

JNIEXPORT jboolean JNICALL JFN(systemDark)(JNIEnv *env, jclass cls) {
    @autoreleasepool {
        NSString *style = [NSUserDefaults.standardUserDefaults stringForKey:@"AppleInterfaceStyle"];
        return [style isEqualToString:@"Dark"] ? JNI_TRUE : JNI_FALSE;
    }
}

static NSArray<NSValue *> *parseRects(NSString *s) {
    NSMutableArray *rects = [NSMutableArray array];
    for (NSString *part in [s componentsSeparatedByString:@";"]) {
        NSArray *n = [part componentsSeparatedByString:@","];
        if (n.count != 4) continue;
        double x = [n[0] doubleValue], y = [n[1] doubleValue], width = [n[2] doubleValue], height = [n[3] doubleValue];
        if (isfinite(x) && isfinite(y) && isfinite(width) && isfinite(height) && width > 0 && height > 0)
            [rects addObject:[NSValue valueWithRect:NSMakeRect(x, y, width, height)]];
    }
    return rects;
}

JNIEXPORT void JNICALL JFN(activate)(JNIEnv *env, jclass cls) {
    @autoreleasepool {
        dispatch_async(dispatch_get_main_queue(), ^{
            [NSApp activateIgnoringOtherApps:YES];
            if (gWin) {
                [gWin makeKeyAndOrderFront:nil];
                syncChromeLayout(gWin, YES);
                layoutLights(gWin);
            }
        });
    }
}

JNIEXPORT jboolean JNICALL JFN(systemReduceMotion)(JNIEnv *env, jclass cls) {
    @autoreleasepool {
        CFPropertyListRef pref = CFPreferencesCopyAppValue(CFSTR("reduceMotion"), CFSTR("com.apple.universalaccess"));
        BOOL enabled = [(__bridge id)pref respondsToSelector:@selector(boolValue)] && [(__bridge NSNumber *)pref boolValue];
        if (pref) CFRelease(pref);
        return enabled ? JNI_TRUE : JNI_FALSE;
    }
}

JNIEXPORT void JNICALL JFN(setDragRegions)(JNIEnv *env, jclass cls, jstring spec) {
    @autoreleasepool {
        NSArray *parts = [toNs(env, spec) componentsSeparatedByString:@"|"];
        NSArray *drag = parseRects(parts[0]);
        NSArray *noDrag = parts.count > 1 ? parseRects(parts[1]) : @[];
        dispatch_async(dispatch_get_main_queue(), ^{ gDragRects = drag; gNoDragRects = noDrag; });
    }
}

JNIEXPORT jstring JNICALL JFN(runtimeInfo)(JNIEnv *env, jclass cls) {
    @autoreleasepool {
        NSOperatingSystemVersion v = NSProcessInfo.processInfo.operatingSystemVersion;
        NSString *style = [NSUserDefaults.standardUserDefaults stringForKey:@"AppleInterfaceStyle"] ?: @"Light";
        NSString *out = [NSString stringWithFormat:@"macos=%ld.%ld.%ld appearance=%@",
                         (long)v.majorVersion, (long)v.minorVersion, (long)v.patchVersion, style];
        return (*env)->NewStringUTF(env, out.UTF8String);
    }
}

// ---------- ADE 后台保活、菜单栏托盘（状态点直接叠加在图标角标）、原生通知与开机自启 ----------

static pthread_mutex_t gEventMutex = PTHREAD_MUTEX_INITIALIZER;
static pthread_cond_t gEventCond = PTHREAD_COND_INITIALIZER;
static NSMutableArray<NSString *> *gEventQueue = nil;
static id<NSObject> gKeepAliveToken = nil;
static NSStatusItem *gStatusItem = nil;
static id gTrayTarget = nil;
static id gNotifDelegate = nil;
static BOOL gNotifInitialized = NO;

static BOOL isPackagedAppBundle(void) {
    NSBundle *bundle = NSBundle.mainBundle;
    return bundle.bundleIdentifier.length > 0 && [bundle.bundlePath hasSuffix:@".app"];
}

static void enqueueHostEvent(NSString *event) {
    if (!event.length) return;
    pthread_mutex_lock(&gEventMutex);
    if (!gEventQueue) gEventQueue = [NSMutableArray array];
    [gEventQueue addObject:event];
    pthread_cond_signal(&gEventCond);
    pthread_mutex_unlock(&gEventMutex);
}

@interface InfinityTrayActionTarget : NSObject
- (void)onStartScreensaver:(id)sender;
- (void)onShowWindow:(id)sender;
- (void)onNewChat:(id)sender;
- (void)onOpenBackground:(id)sender;
- (void)onQuitApp:(id)sender;
@end

@implementation InfinityTrayActionTarget
- (void)onStartScreensaver:(id)sender {
    // 立即护屏不强制唤起主窗口，由护屏宿主直接接管目标显示器。
    enqueueHostEvent(@"screensaver_now");
}
- (void)onShowWindow:(id)sender {
    [NSApp activateIgnoringOtherApps:YES];
    [gWin makeKeyAndOrderFront:nil];
    enqueueHostEvent(@"show");
}
- (void)onNewChat:(id)sender {
    [NSApp activateIgnoringOtherApps:YES];
    [gWin makeKeyAndOrderFront:nil];
    enqueueHostEvent(@"new_chat");
}
- (void)onOpenBackground:(id)sender {
    [NSApp activateIgnoringOtherApps:YES];
    [gWin makeKeyAndOrderFront:nil];
    enqueueHostEvent(@"background");
}
- (void)onQuitApp:(id)sender {
    enqueueHostEvent(@"quit");
}
@end

@interface InfinityNotificationDelegate : NSObject <UNUserNotificationCenterDelegate>
@end

@implementation InfinityNotificationDelegate
- (void)userNotificationCenter:(UNUserNotificationCenter *)center
       willPresentNotification:(UNNotification *)notification
         withCompletionHandler:(void (^)(UNNotificationPresentationOptions))completionHandler {
    completionHandler(UNNotificationPresentationOptionBanner | UNNotificationPresentationOptionSound);
}
- (void)userNotificationCenter:(UNUserNotificationCenter *)center
didReceiveNotificationResponse:(UNNotificationResponse *)response
         withCompletionHandler:(void (^)(void))completionHandler {
    NSString *sessionId = response.notification.request.content.userInfo[@"sessionId"];
    dispatch_async(dispatch_get_main_queue(), ^{
        [NSApp activateIgnoringOtherApps:YES];
        [gWin makeKeyAndOrderFront:nil];
    });
    if ([sessionId isKindOfClass:[NSString class]] && sessionId.length > 0) {
        enqueueHostEvent([@"open_session:" stringByAppendingString:sessionId]);
    } else {
        enqueueHostEvent(@"show");
    }
    completionHandler();
}
@end

static NSBezierPath *infinityGlyphPath(void) {
    // 18x18pt 画布内严格以 (9.0, 9.0) 垂直水平居中绘制 1.55pt 精修莫比乌斯收腰无限符号，不额外占宽。
    NSBezierPath *path = [NSBezierPath bezierPath];
    path.lineWidth = 1.55;
    path.lineCapStyle = NSLineCapStyleRound;
    path.lineJoinStyle = NSLineJoinStyleRound;
    [path moveToPoint:NSMakePoint(9.0, 9.0)];
    [path curveToPoint:NSMakePoint(15.8, 9.0) controlPoint1:NSMakePoint(11.1, 12.6) controlPoint2:NSMakePoint(15.8, 12.3)];
    [path curveToPoint:NSMakePoint(9.0, 9.0) controlPoint1:NSMakePoint(15.8, 5.7) controlPoint2:NSMakePoint(11.1, 5.4)];
    [path curveToPoint:NSMakePoint(2.2, 9.0) controlPoint1:NSMakePoint(6.9, 12.6) controlPoint2:NSMakePoint(2.2, 12.3)];
    [path curveToPoint:NSMakePoint(9.0, 9.0) controlPoint1:NSMakePoint(2.2, 5.7) controlPoint2:NSMakePoint(6.9, 5.4)];
    return path;
}

static NSImage *renderStatusItemImage(int statusLevel) {
    NSImage *img = [NSImage imageWithSize:NSMakeSize(18.0, 18.0) flipped:NO drawingHandler:^BOOL(NSRect dstRect) {
        NSBezierPath *glyph = infinityGlyphPath();
        if (statusLevel == 0) {
            [NSColor.blackColor setStroke];
            [glyph stroke];
            return YES;
        }
        [NSColor.labelColor setStroke];
        [glyph stroke];
        // 状态点直接叠加在 18x18 图标右下角，先清出微距隔离环再填充高对比状态点，零额外占宽。
        NSPoint dotCenter = NSMakePoint(14.5, 4.0);
        CGFloat cutoutR = 3.5;
        CGFloat dotR = 2.5;
        NSGraphicsContext *ctx = NSGraphicsContext.currentContext;
        [ctx saveGraphicsState];
        ctx.compositingOperation = NSCompositingOperationClear;
        [[NSBezierPath bezierPathWithOvalInRect:NSMakeRect(dotCenter.x - cutoutR, dotCenter.y - cutoutR, cutoutR * 2, cutoutR * 2)] fill];
        [ctx restoreGraphicsState];

        NSColor *dotColor = statusLevel == 2
            ? [NSColor colorWithSRGBRed:0.961 green:0.620 blue:0.043 alpha:1.0]
            : [NSColor colorWithSRGBRed:0.239 green:0.608 blue:0.914 alpha:1.0];
        [dotColor setFill];
        [[NSBezierPath bezierPathWithOvalInRect:NSMakeRect(dotCenter.x - dotR, dotCenter.y - dotR, dotR * 2, dotR * 2)] fill];
        return YES;
    }];
    img.template = (statusLevel == 0);
    return img;
}

JNIEXPORT void JNICALL JFN(hideWindow)(JNIEnv *env, jclass cls) {
    @autoreleasepool {
        dispatch_async(dispatch_get_main_queue(), ^{
            if (gWin) [gWin orderOut:nil];
        });
    }
}

JNIEXPORT void JNICALL JFN(setKeepAliveActive)(JNIEnv *env, jclass cls, jboolean active, jstring reason) {
    @autoreleasepool {
        NSString *reasonStr = toNs(env, reason);
        if (!reasonStr.length) reasonStr = @"Infinity Deck active background work";
        dispatch_async(dispatch_get_main_queue(), ^{
            if (active) {
                if (!gKeepAliveToken) {
                    gKeepAliveToken = [NSProcessInfo.processInfo beginActivityWithOptions:NSActivityUserInitiated reason:reasonStr];
                }
            } else {
                if (gKeepAliveToken) {
                    [NSProcessInfo.processInfo endActivity:gKeepAliveToken];
                    gKeepAliveToken = nil;
                }
            }
        });
    }
}

static void exitScreensaverOverlayInternal(BOOL restorePreviousApp);

JNIEXPORT void JNICALL JFN(updateStatusItem)(
    JNIEnv *env, jclass cls, jint statusLevel,
    jstring summary, jstring metrics,
    jstring screensaverLabel, jstring showLabel, jstring newChatLabel, jstring backgroundLabel, jstring quitLabel
) {
    @autoreleasepool {
        NSString *summaryStr = toNs(env, summary);
        NSString *metricsStr = toNs(env, metrics);
        NSString *screensaverStr = toNs(env, screensaverLabel);
        NSString *showStr = toNs(env, showLabel);
        NSString *newChatStr = toNs(env, newChatLabel);
        NSString *bgStr = toNs(env, backgroundLabel);
        NSString *quitStr = toNs(env, quitLabel);
        dispatch_async(dispatch_get_main_queue(), ^{
            if (!gTrayTarget) gTrayTarget = [[InfinityTrayActionTarget alloc] init];
            if (!gStatusItem) {
                gStatusItem = [NSStatusBar.systemStatusBar statusItemWithLength:NSSquareStatusItemLength];
                gStatusItem.button.imagePosition = NSImageOnly;
            }
            gStatusItem.button.image = renderStatusItemImage((int)statusLevel);
            gStatusItem.button.toolTip = metricsStr.length ? [NSString stringWithFormat:@"%@ · %@", summaryStr, metricsStr] : summaryStr;

            NSMenu *menu = [[NSMenu alloc] initWithTitle:@"Infinity Deck"];
            menu.autoenablesItems = NO;

            NSMenuItem *head = [[NSMenuItem alloc] initWithTitle:summaryStr action:nil keyEquivalent:@""];
            head.enabled = NO;
            [menu addItem:head];
            if (metricsStr.length > 0) {
                NSMenuItem *stat = [[NSMenuItem alloc] initWithTitle:metricsStr action:nil keyEquivalent:@""];
                stat.enabled = NO;
                [menu addItem:stat];
            }
            [menu addItem:[NSMenuItem separatorItem]];

            if (screensaverStr.length > 0) {
                NSMenuItem *ssItem = [[NSMenuItem alloc] initWithTitle:screensaverStr action:@selector(onStartScreensaver:) keyEquivalent:@""];
                ssItem.target = gTrayTarget;
                [menu addItem:ssItem];
                [menu addItem:[NSMenuItem separatorItem]];
            }

            NSMenuItem *showItem = [[NSMenuItem alloc] initWithTitle:showStr action:@selector(onShowWindow:) keyEquivalent:@""];
            showItem.target = gTrayTarget;
            [menu addItem:showItem];

            NSMenuItem *newChatItem = [[NSMenuItem alloc] initWithTitle:newChatStr action:@selector(onNewChat:) keyEquivalent:@"n"];
            newChatItem.keyEquivalentModifierMask = NSEventModifierFlagCommand;
            newChatItem.target = gTrayTarget;
            [menu addItem:newChatItem];

            NSMenuItem *bgItem = [[NSMenuItem alloc] initWithTitle:bgStr action:@selector(onOpenBackground:) keyEquivalent:@""];
            bgItem.target = gTrayTarget;
            [menu addItem:bgItem];

            [menu addItem:[NSMenuItem separatorItem]];

            NSMenuItem *quitItem = [[NSMenuItem alloc] initWithTitle:quitStr action:@selector(onQuitApp:) keyEquivalent:@"q"];
            quitItem.keyEquivalentModifierMask = NSEventModifierFlagCommand;
            quitItem.target = gTrayTarget;
            [menu addItem:quitItem];

            gStatusItem.menu = menu;
        });
    }
}

JNIEXPORT void JNICALL JFN(removeStatusItem)(JNIEnv *env, jclass cls) {
    @autoreleasepool {
        dispatch_async(dispatch_get_main_queue(), ^{
            exitScreensaverOverlayInternal(NO);
            if (gStatusItem) {
                [NSStatusBar.systemStatusBar removeStatusItem:gStatusItem];
                gStatusItem = nil;
            }
            if (gKeepAliveToken) {
                [NSProcessInfo.processInfo endActivity:gKeepAliveToken];
                gKeepAliveToken = nil;
            }
        });
        pthread_mutex_lock(&gEventMutex);
        pthread_cond_broadcast(&gEventCond);
        pthread_mutex_unlock(&gEventMutex);
    }
}

JNIEXPORT jstring JNICALL JFN(waitHostEvent)(JNIEnv *env, jclass cls, jint timeoutMs) {
    @autoreleasepool {
        NSString *event = nil;
        pthread_mutex_lock(&gEventMutex);
        if (!gEventQueue.count && timeoutMs > 0) {
            struct timeval tv;
            gettimeofday(&tv, NULL);
            int64_t totalUsec = (int64_t)tv.tv_sec * 1000000LL + tv.tv_usec + (int64_t)timeoutMs * 1000LL;
            struct timespec ts;
            ts.tv_sec = (time_t)(totalUsec / 1000000LL);
            ts.tv_nsec = (long)((totalUsec % 1000000LL) * 1000LL);
            pthread_cond_timedwait(&gEventCond, &gEventMutex, &ts);
        }
        if (gEventQueue.count > 0) {
            event = gEventQueue[0];
            [gEventQueue removeObjectAtIndex:0];
        }
        pthread_mutex_unlock(&gEventMutex);
        return event ? (*env)->NewStringUTF(env, event.UTF8String) : NULL;
    }
}

JNIEXPORT void JNICALL JFN(requestNotificationPermission)(JNIEnv *env, jclass cls) {
    @autoreleasepool {
        if (!isPackagedAppBundle()) return;
        dispatch_async(dispatch_get_main_queue(), ^{
            @try {
                UNUserNotificationCenter *center = UNUserNotificationCenter.currentNotificationCenter;
                if (!gNotifDelegate) gNotifDelegate = [[InfinityNotificationDelegate alloc] init];
                center.delegate = gNotifDelegate;
                if (!gNotifInitialized) {
                    gNotifInitialized = YES;
                    [center requestAuthorizationWithOptions:(UNAuthorizationOptionAlert | UNAuthorizationOptionSound | UNAuthorizationOptionBadge)
                                          completionHandler:^(BOOL granted, NSError * _Nullable error) {}];
                }
            } @catch (NSException *exception) {
                // 非打包环境或系统通知守护不可用时静默降级，不中断主应用。
            }
        });
    }
}

JNIEXPORT void JNICALL JFN(postNotification)(JNIEnv *env, jclass cls, jstring identifier, jstring title, jstring body, jstring sessionId) {
    @autoreleasepool {
        if (!isPackagedAppBundle()) return;
        NSString *idStr = toNs(env, identifier);
        NSString *titleStr = toNs(env, title);
        NSString *bodyStr = toNs(env, body);
        NSString *sessionStr = toNs(env, sessionId);
        if (!idStr.length) idStr = NSUUID.UUID.UUIDString;
        dispatch_async(dispatch_get_main_queue(), ^{
            @try {
                UNUserNotificationCenter *center = UNUserNotificationCenter.currentNotificationCenter;
                if (!gNotifDelegate) gNotifDelegate = [[InfinityNotificationDelegate alloc] init];
                center.delegate = gNotifDelegate;
                UNMutableNotificationContent *content = [[UNMutableNotificationContent alloc] init];
                content.title = titleStr;
                content.body = bodyStr;
                content.sound = UNNotificationSound.defaultSound;
                if (sessionStr.length > 0) {
                    content.userInfo = @{ @"sessionId": sessionStr };
                }
                UNNotificationRequest *req = [UNNotificationRequest requestWithIdentifier:idStr content:content trigger:nil];
                [center addNotificationRequest:req withCompletionHandler:^(NSError * _Nullable error) {}];
            } @catch (NSException *exception) {
                // 静默降级
            }
        });
    }
}

JNIEXPORT jboolean JNICALL JFN(setLaunchAtLogin)(JNIEnv *env, jclass cls, jboolean enabled) {
    @autoreleasepool {
        if (!isPackagedAppBundle()) return JNI_FALSE;
        if (@available(macOS 13.0, *)) {
            @try {
                NSError *err = nil;
                SMAppService *svc = SMAppService.mainAppService;
                BOOL ok = enabled ? [svc registerAndReturnError:&err] : [svc unregisterAndReturnError:&err];
                return ok ? JNI_TRUE : JNI_FALSE;
            } @catch (NSException *exception) {
                return JNI_FALSE;
            }
        }
        return JNI_FALSE;
    }
}

JNIEXPORT jboolean JNICALL JFN(isLaunchAtLoginEnabled)(JNIEnv *env, jclass cls) {
    @autoreleasepool {
        if (!isPackagedAppBundle()) return JNI_FALSE;
        if (@available(macOS 13.0, *)) {
            @try {
                return SMAppService.mainAppService.status == SMAppServiceStatusEnabled ? JNI_TRUE : JNI_FALSE;
            } @catch (NSException *exception) {
                return JNI_FALSE;
            }
        }
        return JNI_FALSE;
    }
}

// ---------- macOS 原生多屏 OLED 待机护屏（零权限全局空闲检测、多屏纯黑遮罩、隐藏光标与防微震唤醒） ----------

@interface InfinityBlackoutWindow : NSWindow
@end
@implementation InfinityBlackoutWindow
- (BOOL)canBecomeKeyWindow { return YES; }
- (BOOL)canBecomeMainWindow { return NO; }
- (NSRect)constrainFrameRect:(NSRect)frameRect toScreen:(NSScreen *)screen { return frameRect; }
@end

static __weak NSWindow *gScreensaverPrimaryWin = nil;
static NSMutableArray<NSWindow *> *gBlackoutWindows = nil;
static NSRunningApplication *gPrevFrontApp = nil;
static id gScreensaverLocalMonitor = nil;
static NSMutableArray *gScreensaverWorkspaceObservers = nil;
static NSMutableArray *gScreensaverAppObservers = nil;
static BOOL gScreensaverCursorHidden = NO;
static BOOL gHasSavedPresentationOptions = NO;
static NSApplicationPresentationOptions gSavedPresentationOptions = NSApplicationPresentationDefault;
static NSRect gScreensaverTargetFrame;
static BOOL gHasScreensaverTargetFrame = NO;
static BOOL gEnforcingScreensaverFrame = NO;
static NSPoint gScreensaverStartMouseLoc;
static CFTimeInterval gScreensaverEnteredAt = 0.0;
static _Atomic BOOL gScreensaverActive = NO;
static uint64_t gScreensaverSessionGen = 0;

static pthread_mutex_t gScreensaverDebugMutex = PTHREAD_MUTEX_INITIALIZER;
typedef struct {
    BOOL active;
    long level;
    double x;
    double y;
    double w;
    double h;
    unsigned long blackouts;
    BOOL hideMenu;
    BOOL hideDock;
} ScreensaverDebugSnapshot;
static ScreensaverDebugSnapshot gScreensaverDebugSnapshot = { NO, 0L, 0.0, 0.0, 0.0, 0.0, 0UL, NO, NO };

enum { kMaxTrackedDisplays = 32 };

static inline void runOnMainAsync(dispatch_block_t block) {
    if ([NSThread isMainThread]) {
        block();
    } else {
        dispatch_async(dispatch_get_main_queue(), block);
    }
}

// 仅在 AppKit 主线程刷新调试快照；跨线程诊断查询仅读本地互斥锁快照，绝不反向 dispatch_sync 主队列。
static void updateScreensaverDebugSnapshotOnMain(void) {
    BOOL active = atomic_load(&gScreensaverActive);
    NSWindow *primary = gScreensaverPrimaryWin;
    NSRect f = primary ? primary.frame : NSZeroRect;
    long level = primary ? (long)primary.level : 0L;
    unsigned long blackouts = gBlackoutWindows ? (unsigned long)gBlackoutWindows.count : 0UL;
    NSApplicationPresentationOptions opts = NSApp ? NSApp.presentationOptions : NSApplicationPresentationDefault;
    BOOL hideMenu = (opts & NSApplicationPresentationHideMenuBar) != 0;
    BOOL hideDock = (opts & NSApplicationPresentationHideDock) != 0;

    pthread_mutex_lock(&gScreensaverDebugMutex);
    gScreensaverDebugSnapshot.active = active;
    gScreensaverDebugSnapshot.level = level;
    gScreensaverDebugSnapshot.x = f.origin.x;
    gScreensaverDebugSnapshot.y = f.origin.y;
    gScreensaverDebugSnapshot.w = f.size.width;
    gScreensaverDebugSnapshot.h = f.size.height;
    gScreensaverDebugSnapshot.blackouts = blackouts;
    gScreensaverDebugSnapshot.hideMenu = hideMenu;
    gScreensaverDebugSnapshot.hideDock = hideDock;
    pthread_mutex_unlock(&gScreensaverDebugMutex);
}

// 纯 CoreGraphics 线程安全枚举活跃显示器：过滤镜像从屏并将主屏固定在索引 0，
// 避免经 dispatch_sync(main_queue) 读 NSScreen 触发与 AWT EDT / CAccessibility 的 AB-BA 死锁。
static uint32_t collectActiveDisplays(CGDirectDisplayID *outIds, uint32_t capacity) {
    if (!outIds || capacity == 0) return 0;
    CGDirectDisplayID rawIds[kMaxTrackedDisplays];
    uint32_t maxCount = capacity < kMaxTrackedDisplays ? capacity : kMaxTrackedDisplays;
    uint32_t rawCount = 0;
    if (CGGetActiveDisplayList(maxCount, rawIds, &rawCount) != kCGErrorSuccess || rawCount == 0) {
        return 0;
    }
    uint32_t count = 0;
    for (uint32_t i = 0; i < rawCount; i++) {
        if (CGDisplayMirrorsDisplay(rawIds[i]) != kCGNullDirectDisplay) {
            continue;
        }
        outIds[count++] = rawIds[i];
    }
    if (count == 0) {
        outIds[0] = CGMainDisplayID();
        return 1;
    }
    CGDirectDisplayID mainId = CGMainDisplayID();
    for (uint32_t i = 0; i < count; i++) {
        if (outIds[i] == mainId) {
            if (i != 0) {
                CGDirectDisplayID tmp = outIds[0];
                outIds[0] = outIds[i];
                outIds[i] = tmp;
            }
            break;
        }
    }
    return count;
}

static NSScreen *screenForDisplayIndex(
    NSInteger index,
    const CGDirectDisplayID *activeIds,
    uint32_t activeCount,
    NSArray<NSScreen *> *screens
) {
    if (!screens.count) return nil;
    if (index >= 0 && (uint32_t)index < activeCount) {
        CGDirectDisplayID targetDid = activeIds[index];
        for (NSScreen *s in screens) {
            NSNumber *num = s.deviceDescription[@"NSScreenNumber"];
            if (num && (CGDirectDisplayID)num.unsignedIntValue == targetDid) {
                return s;
            }
        }
    }
    if (index >= 0 && (NSUInteger)index < screens.count) {
        return screens[(NSUInteger)index];
    }
    return screens[0];
}

static void removeScreensaverMonitorsAndObservers(void) {
    if (gScreensaverLocalMonitor) {
        [NSEvent removeMonitor:gScreensaverLocalMonitor];
        gScreensaverLocalMonitor = nil;
    }
    if (gScreensaverWorkspaceObservers) {
        NSNotificationCenter *wsCenter = NSWorkspace.sharedWorkspace.notificationCenter;
        for (id obs in gScreensaverWorkspaceObservers) {
            [wsCenter removeObserver:obs];
        }
        [gScreensaverWorkspaceObservers removeAllObjects];
    }
    if (gScreensaverAppObservers) {
        NSNotificationCenter *defaultCenter = NSNotificationCenter.defaultCenter;
        for (id obs in gScreensaverAppObservers) {
            [defaultCenter removeObserver:obs];
        }
        [gScreensaverAppObservers removeAllObjects];
    }
}

static void closeAllBlackoutWindows(void) {
    if (!gBlackoutWindows) return;
    for (NSWindow *bw in gBlackoutWindows) {
        [bw orderOut:nil];
        [bw close];
    }
    [gBlackoutWindows removeAllObjects];
}

static void enforceScreensaverPrimaryGeometry(void) {
    if (!atomic_load(&gScreensaverActive) || gEnforcingScreensaverFrame) return;
    NSWindow *primary = gScreensaverPrimaryWin;
    if (!primary || !gHasScreensaverTargetFrame) return;
    gEnforcingScreensaverFrame = YES;
    @try {
        NSWindowLevel targetLevel = NSScreenSaverWindowLevel + 1;
        if (primary.level < targetLevel) {
            primary.level = targetLevel;
        }
        if (!NSEqualRects(primary.frame, gScreensaverTargetFrame)) {
            [primary setFrame:gScreensaverTargetFrame display:YES];
        }
    } @finally {
        gEnforcingScreensaverFrame = NO;
    }
    updateScreensaverDebugSnapshotOnMain();
}

static void exitScreensaverOverlayInternal(BOOL restorePreviousApp) {
    gScreensaverSessionGen += 1;
    removeScreensaverMonitorsAndObservers();
    if (gScreensaverCursorHidden) {
        [NSCursor unhide];
        gScreensaverCursorHidden = NO;
    }
    if (gHasSavedPresentationOptions) {
        NSApp.presentationOptions = gSavedPresentationOptions;
        gHasSavedPresentationOptions = NO;
    }
    closeAllBlackoutWindows();
    NSWindow *primary = gScreensaverPrimaryWin;
    gScreensaverPrimaryWin = nil;
    gHasScreensaverTargetFrame = NO;
    if (primary) {
        [primary orderOut:nil];
    }
    atomic_store(&gScreensaverActive, NO);
    updateScreensaverDebugSnapshotOnMain();
    NSRunningApplication *prevApp = gPrevFrontApp;
    gPrevFrontApp = nil;
    if (restorePreviousApp && prevApp && !prevApp.terminated) {
        [prevApp activateWithOptions:0];
    }
}

static void triggerScreensaverWakeOnMain(BOOL restorePreviousApp) {
    if (!atomic_load(&gScreensaverActive)) return;
    exitScreensaverOverlayInternal(restorePreviousApp);
    enqueueHostEvent(@"screensaver_wake");
}

static void applyScreensaverOverlayOnMain(
    NSString *titleStr,
    int primaryDisplayIndex,
    NSArray<NSNumber *> *blackoutIndices,
    BOOL hideCursor,
    uint64_t expectedGen,
    int attempt
) {
    if (expectedGen != gScreensaverSessionGen) return;
    NSWindow *primaryWin = findExactWindowByTitle(titleStr);
    if (!primaryWin) {
        if (attempt < 10) {
            dispatch_after(dispatch_time(DISPATCH_TIME_NOW, (int64_t)(35 * NSEC_PER_MSEC)), dispatch_get_main_queue(), ^{
                applyScreensaverOverlayOnMain(titleStr, primaryDisplayIndex, blackoutIndices, hideCursor, expectedGen, attempt + 1);
            });
        }
        return;
    }

    NSArray<NSScreen *> *screens = NSScreen.screens;
    if (!screens.count) return;
    CGDirectDisplayID activeIds[kMaxTrackedDisplays];
    uint32_t activeCount = collectActiveDisplays(activeIds, kMaxTrackedDisplays);
    NSInteger safePrimaryIdx = (primaryDisplayIndex >= 0 &&
        ((activeCount > 0 && (uint32_t)primaryDisplayIndex < activeCount) ||
         (activeCount == 0 && (NSUInteger)primaryDisplayIndex < screens.count)))
        ? (NSInteger)primaryDisplayIndex : 0;
    NSScreen *targetScreen = screenForDisplayIndex(safePrimaryIdx, activeIds, activeCount, screens);
    if (!targetScreen) return;

    // 若本次调用前尚未记录前一个前台应用，且当前前台应用不是本进程，记录以便唤醒时无缝切回。
    if (!gPrevFrontApp) {
        NSRunningApplication *front = NSWorkspace.sharedWorkspace.frontmostApplication;
        if (front && front.processIdentifier != NSProcessInfo.processInfo.processIdentifier) {
            gPrevFrontApp = front;
        }
    }

    removeScreensaverMonitorsAndObservers();
    closeAllBlackoutWindows();

    // 必须先激活本进程并隐藏系统菜单栏与程序坞，macOS 才会释放顶部 30pt 菜单栏区域并取消多屏独立空间菜单栏。
    [NSApp activateIgnoringOtherApps:YES];
    if (!gHasSavedPresentationOptions) {
        gSavedPresentationOptions = NSApp.presentationOptions;
        gHasSavedPresentationOptions = YES;
    }
    NSApp.presentationOptions = NSApplicationPresentationHideMenuBar | NSApplicationPresentationHideDock;

    NSWindowCollectionBehavior behavior =
        NSWindowCollectionBehaviorCanJoinAllSpaces |
        NSWindowCollectionBehaviorFullScreenAuxiliary |
        NSWindowCollectionBehaviorStationary |
        NSWindowCollectionBehaviorIgnoresCycle;

    // 所有受保护显示器（包含主目标屏自身）先铺一层不受 constrainFrameRect 约束的纯黑原生遮罩（level = 1000），
    // 彻底盖住主副屏顶部 30pt 菜单栏与刘海区域，防止 AWT 首帧或约束回弹露出顶栏。
    if (!gBlackoutWindows) gBlackoutWindows = [NSMutableArray array];
    NSMutableOrderedSet<NSScreen *> *protectedScreens = [NSMutableOrderedSet orderedSetWithObject:targetScreen];
    for (NSNumber *num in blackoutIndices) {
        NSInteger idx = num.integerValue;
        BOOL inRange = idx >= 0 &&
            ((activeCount > 0 && (uint32_t)idx < activeCount) ||
             (activeCount == 0 && (NSUInteger)idx < screens.count));
        if (!inRange) continue;
        NSScreen *subScreen = screenForDisplayIndex(idx, activeIds, activeCount, screens);
        if (subScreen) {
            [protectedScreens addObject:subScreen];
        }
    }
    for (NSScreen *subScreen in protectedScreens) {
        InfinityBlackoutWindow *bw = [[InfinityBlackoutWindow alloc]
            initWithContentRect:subScreen.frame
                      styleMask:NSWindowStyleMaskBorderless
                        backing:NSBackingStoreBuffered
                          defer:NO];
        bw.releasedWhenClosed = NO;
        bw.level = NSScreenSaverWindowLevel;
        bw.collectionBehavior = behavior;
        bw.opaque = YES;
        bw.backgroundColor = NSColor.blackColor;
        bw.hasShadow = NO;
        bw.hidesOnDeactivate = NO;
        [bw setFrame:subScreen.frame display:YES];
        [bw orderFrontRegardless];
        [gBlackoutWindows addObject:bw];
    }

    // 主动画 Compose 窗置于主屏纯黑遮罩正上方（level = 1001），绝不依赖 Compose alwaysOnTop（其会降级为 Floating=3 压在菜单栏下方）。
    gScreensaverPrimaryWin = primaryWin;
    gScreensaverTargetFrame = targetScreen.frame;
    gHasScreensaverTargetFrame = YES;
    primaryWin.level = NSScreenSaverWindowLevel + 1;
    primaryWin.collectionBehavior = behavior;
    primaryWin.opaque = YES;
    primaryWin.backgroundColor = NSColor.blackColor;
    primaryWin.hasShadow = NO;
    primaryWin.hidesOnDeactivate = NO;
    primaryWin.ignoresMouseEvents = NO;
    [primaryWin setFrame:targetScreen.frame display:YES];
    [primaryWin orderFrontRegardless];
    [primaryWin makeKeyAndOrderFront:nil];

    if (hideCursor && !gScreensaverCursorHidden) {
        [NSCursor hide];
        gScreensaverCursorHidden = YES;
    }

    gScreensaverEnteredAt = CACurrentMediaTime();
    gScreensaverStartMouseLoc = NSEvent.mouseLocation;
    atomic_store(&gScreensaverActive, YES);
    updateScreensaverDebugSnapshotOnMain();

    // AWT 在窗口显示瞬间可能补发一轮 setBounds/setLevel，延迟 90ms 与监听位置/尺寸变化时自动回正至全屏与 level=1001。
    dispatch_after(dispatch_time(DISPATCH_TIME_NOW, (int64_t)(90 * NSEC_PER_MSEC)), dispatch_get_main_queue(), ^{
        if (expectedGen == gScreensaverSessionGen) {
            NSApp.presentationOptions = NSApplicationPresentationHideMenuBar | NSApplicationPresentationHideDock;
            enforceScreensaverPrimaryGeometry();
            updateScreensaverDebugSnapshotOnMain();
        }
    });

    NSEventMask wakeMask =
        NSEventMaskKeyDown |
        NSEventMaskLeftMouseDown |
        NSEventMaskRightMouseDown |
        NSEventMaskOtherMouseDown |
        NSEventMaskScrollWheel |
        NSEventMaskMouseMoved |
        NSEventMaskLeftMouseDragged;

    gScreensaverLocalMonitor = [NSEvent addLocalMonitorForEventsMatchingMask:wakeMask handler:^NSEvent *(NSEvent *event) {
        if (!atomic_load(&gScreensaverActive)) return event;
        CFTimeInterval elapsed = CACurrentMediaTime() - gScreensaverEnteredAt;
        if (event.type == NSEventTypeMouseMoved) {
            // 350ms 初始宽限避免刚点完「立即护屏」时的手部余颤立即误退；之后需移动满 24pt 才唤醒。
            if (elapsed < 0.35) {
                gScreensaverStartMouseLoc = NSEvent.mouseLocation;
                return event;
            }
            NSPoint cur = NSEvent.mouseLocation;
            if (hypot(cur.x - gScreensaverStartMouseLoc.x, cur.y - gScreensaverStartMouseLoc.y) >= 24.0) {
                triggerScreensaverWakeOnMain(YES);
                return nil;
            }
            return event;
        }
        // 按键、点击或滚轮在 150ms 防抖后立即唤醒，并消费该事件避免穿透误触后台应用。
        if (elapsed < 0.15) return nil;
        triggerScreensaverWakeOnMain(YES);
        return nil;
    }];

    if (!gScreensaverWorkspaceObservers) gScreensaverWorkspaceObservers = [NSMutableArray array];
    NSNotificationCenter *wsCenter = NSWorkspace.sharedWorkspace.notificationCenter;
    for (NSNotificationName name in @[
        NSWorkspaceScreensDidSleepNotification,
        NSWorkspaceWillSleepNotification,
        NSWorkspaceSessionDidResignActiveNotification,
    ]) {
        [gScreensaverWorkspaceObservers addObject:[wsCenter addObserverForName:name object:nil queue:NSOperationQueue.mainQueue usingBlock:^(NSNotification *note) {
            triggerScreensaverWakeOnMain(NO);
        }]];
    }

    if (!gScreensaverAppObservers) gScreensaverAppObservers = [NSMutableArray array];
    NSNotificationCenter *appCenter = NSNotificationCenter.defaultCenter;
    for (NSNotificationName name in @[NSWindowDidMoveNotification, NSWindowDidResizeNotification]) {
        [gScreensaverAppObservers addObject:[appCenter addObserverForName:name object:primaryWin queue:NSOperationQueue.mainQueue usingBlock:^(NSNotification *note) {
            if (expectedGen == gScreensaverSessionGen) {
                enforceScreensaverPrimaryGeometry();
            }
        }]];
    }
    for (NSNotificationName name in @[
        NSApplicationDidChangeScreenParametersNotification,
        NSApplicationDidResignActiveNotification,
    ]) {
        [gScreensaverAppObservers addObject:[appCenter addObserverForName:name object:nil queue:NSOperationQueue.mainQueue usingBlock:^(NSNotification *note) {
            // 切出其他应用（如 Cmd+Tab、系统锁屏）或显示器插拔时立即有序退场，绝不残留黑窗或隐藏光标。
            CFTimeInterval elapsed = CACurrentMediaTime() - gScreensaverEnteredAt;
            if ([name isEqualToString:NSApplicationDidResignActiveNotification] && elapsed < 0.45) return;
            triggerScreensaverWakeOnMain(NO);
        }]];
    }
}

JNIEXPORT jdouble JNICALL JFN(systemIdleSeconds)(JNIEnv *env, jclass cls) {
    @autoreleasepool {
        CFTimeInterval idle = CGEventSourceSecondsSinceLastEventType(
            kCGEventSourceStateCombinedSessionState,
            kCGAnyInputEventType
        );
        if (!isfinite(idle) || idle < 0.0) return 0.0;
        return (jdouble)idle;
    }
}

JNIEXPORT jstring JNICALL JFN(listDisplays)(JNIEnv *env, jclass cls) {
    @autoreleasepool {
        CGDirectDisplayID displays[kMaxTrackedDisplays];
        uint32_t count = collectActiveDisplays(displays, kMaxTrackedDisplays);
        if (count == 0) {
            return (*env)->NewStringUTF(env, "");
        }
        CGDirectDisplayID mainId = CGMainDisplayID();
        CGRect mainBounds = CGDisplayBounds(mainId);
        double mainHeight = mainBounds.size.height;
        NSMutableString *buf = [NSMutableString string];
        for (uint32_t i = 0; i < count; i++) {
            CGDirectDisplayID did = displays[i];
            CGRect b = CGDisplayBounds(did);
            // 将 Quartz 左上原点逻辑点转换为 AppKit 全局逻辑点（主屏左下为原点，Y 向上）。
            double appKitX = b.origin.x;
            double appKitY = mainHeight - (b.origin.y + b.size.height);
            BOOL isBuiltIn = CGDisplayIsBuiltin(did) ? YES : NO;
            BOOL isMain = (did == mainId);
            [buf appendFormat:@"%u,%.1f,%.1f,%.1f,%.1f,%d,%d\n",
                (unsigned int)i, appKitX, appKitY, b.size.width, b.size.height,
                isMain ? 1 : 0, isBuiltIn ? 1 : 0];
        }
        return (*env)->NewStringUTF(env, buf.UTF8String);
    }
}

JNIEXPORT void JNICALL JFN(enterScreensaverOverlay)(
    JNIEnv *env, jclass cls,
    jstring windowTitle, jint primaryDisplayIndex, jstring blackoutIndicesCsv, jboolean hideCursor
) {
    @autoreleasepool {
        NSString *titleStr = toNs(env, windowTitle);
        NSString *csvStr = toNs(env, blackoutIndicesCsv);
        NSMutableArray<NSNumber *> *blackouts = [NSMutableArray array];
        for (NSString *part in [csvStr componentsSeparatedByString:@","]) {
            NSString *trimmed = [part stringByTrimmingCharactersInSet:NSCharacterSet.whitespaceAndNewlineCharacterSet];
            if (trimmed.length > 0) {
                [blackouts addObject:@(trimmed.integerValue)];
            }
        }
        BOOL shouldHideCursor = (hideCursor == JNI_TRUE);
        runOnMainAsync(^{
            gScreensaverSessionGen += 1;
            uint64_t gen = gScreensaverSessionGen;
            applyScreensaverOverlayOnMain(titleStr, (int)primaryDisplayIndex, blackouts, shouldHideCursor, gen, 0);
        });
    }
}

JNIEXPORT void JNICALL JFN(exitScreensaverOverlay)(JNIEnv *env, jclass cls, jboolean restorePreviousApp) {
    @autoreleasepool {
        BOOL restore = (restorePreviousApp == JNI_TRUE);
        runOnMainAsync(^{
            exitScreensaverOverlayInternal(restore);
        });
    }
}

JNIEXPORT jboolean JNICALL JFN(isScreensaverOverlayActive)(JNIEnv *env, jclass cls) {
    return atomic_load(&gScreensaverActive) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL JFN(screensaverOverlayDebugInfo)(JNIEnv *env, jclass cls) {
    @autoreleasepool {
        if ([NSThread isMainThread]) {
            updateScreensaverDebugSnapshotOnMain();
        }
        ScreensaverDebugSnapshot snap;
        pthread_mutex_lock(&gScreensaverDebugMutex);
        snap = gScreensaverDebugSnapshot;
        pthread_mutex_unlock(&gScreensaverDebugMutex);
        NSString *info = [NSString stringWithFormat:@"active=%d level=%ld frame=%.1f,%.1f,%.1f,%.1f blackouts=%lu hideMenu=%d hideDock=%d",
            snap.active ? 1 : 0, snap.level, snap.x, snap.y, snap.w, snap.h,
            snap.blackouts, snap.hideMenu ? 1 : 0, snap.hideDock ? 1 : 0];
        return (*env)->NewStringUTF(env, info.UTF8String);
    }
}

// 只查询当前进程与系统压力。内核导出的值与 dispatch 内存压力等级一致，读不到时保留缺测。
#define MEMORY_JFN(name) Java_com_promenar_infinity_domain_runtime_RuntimeMemoryNative_##name

JNIEXPORT jlongArray JNICALL MEMORY_JFN(snapshot)(JNIEnv *env, jclass cls) {
    jlong values[2] = {-1, 0};
    mach_task_basic_info_data_t info = {0};
    mach_msg_type_number_t count = MACH_TASK_BASIC_INFO_COUNT;
    if (task_info(mach_task_self(), MACH_TASK_BASIC_INFO, (task_info_t)&info, &count) == KERN_SUCCESS) {
        values[0] = (jlong)info.resident_size;
    }
    uint32_t pressure = 0;
    size_t n = sizeof(pressure);
    if (sysctlbyname("kern.memorystatus_vm_pressure_level", &pressure, &n, NULL, 0) == 0 &&
        n == sizeof(pressure)) {
        values[1] = pressure;
    }
    jlongArray result = (*env)->NewLongArray(env, 2);
    if (result) (*env)->SetLongArrayRegion(env, result, 0, 2, values);
    return result;
}

// 系统通知队列的线程不一定由 JVM 创建，只在回调期间附着。
static void withMemoryEnv(JavaVM *vm, void (^work)(JNIEnv *)) {
    JNIEnv *env = NULL;
    jint state = (*vm)->GetEnv(vm, (void **)&env, JNI_VERSION_1_8);
    if (state == JNI_EDETACHED) {
        if ((*vm)->AttachCurrentThreadAsDaemon(vm, (void **)&env, NULL) != JNI_OK) return;
    } else if (state != JNI_OK) {
        return;
    }
    work(env);
    if ((*env)->ExceptionCheck(env)) (*env)->ExceptionClear(env);
    if (state == JNI_EDETACHED) (*vm)->DetachCurrentThread(vm);
}

JNIEXPORT jlong JNICALL MEMORY_JFN(subscribe)(JNIEnv *env, jclass cls, jobject listener) {
    JavaVM *vm = NULL;
    if ((*env)->GetJavaVM(env, &vm) != JNI_OK) return 0;
    jclass type = (*env)->GetObjectClass(env, listener);
    if (!type) return 0;
    jmethodID accept = (*env)->GetMethodID(env, type, "accept", "(I)V");
    if (!accept) return 0;
    jobject sink = (*env)->NewGlobalRef(env, listener);
    if (!sink) return 0;
    dispatch_source_t source = dispatch_source_create(DISPATCH_SOURCE_TYPE_MEMORYPRESSURE, 0,
        DISPATCH_MEMORYPRESSURE_NORMAL | DISPATCH_MEMORYPRESSURE_WARN | DISPATCH_MEMORYPRESSURE_CRITICAL,
        dispatch_get_global_queue(QOS_CLASS_UTILITY, 0));
    if (!source) {
        (*env)->DeleteGlobalRef(env, sink);
        return 0;
    }
    __weak dispatch_source_t weakSource = source;
    dispatch_source_set_event_handler(source, ^{
        dispatch_source_t current = weakSource;
        if (!current) return;
        jint level = (jint)dispatch_source_get_data(current);
        withMemoryEnv(vm, ^(JNIEnv *thread) {
            (*thread)->CallVoidMethod(thread, sink, accept, level);
        });
    });
    // 等本次事件处理完成再释放 Kotlin 回调，避免取消和投递并发时访问失效引用。
    dispatch_source_set_cancel_handler(source, ^{
        withMemoryEnv(vm, ^(JNIEnv *thread) { (*thread)->DeleteGlobalRef(thread, sink); });
    });
    dispatch_activate(source);
    return (jlong)(intptr_t)(__bridge_retained void *)source;
}

JNIEXPORT void JNICALL MEMORY_JFN(unsubscribe)(JNIEnv *env, jclass cls, jlong handle) {
    if (!handle) return;
    dispatch_source_t source = (__bridge_transfer dispatch_source_t)(void *)(intptr_t)handle;
    dispatch_source_cancel(source);
}
