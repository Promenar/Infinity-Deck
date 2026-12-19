// macOS 系统 WKWebView 原生桥：支持内嵌 AWT 窗口（模式 B 底层打洞）与离屏快照渲染。
// 所有 AppKit/WebKit 调用在主线程执行；每个 JNI 入口均包裹 @autoreleasepool。
#import <Cocoa/Cocoa.h>
#import <WebKit/WebKit.h>
#import <QuartzCore/QuartzCore.h>
#import <PDFKit/PDFKit.h>
#include <jni.h>
#include <math.h>
#include <stdint.h>
#include <stdlib.h>
#include <stdatomic.h>

#define JFN(name) Java_com_promenar_infinity_desktop_nativebridge_WkBridgeNative_##name

static JavaVM *gJvm;

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *reserved) {
    @autoreleasepool {
        gJvm = vm;
        return JNI_VERSION_1_8;
    }
}

static JNIEnv *envForThread(void) {
    JNIEnv *env = NULL;
    if ((*gJvm)->GetEnv(gJvm, (void **)&env, JNI_VERSION_1_8) != JNI_OK) {
        if ((*gJvm)->AttachCurrentThreadAsDaemon(gJvm, (void **)&env, NULL) != JNI_OK) return NULL;
    }
    return env;
}

static NSString *toNs(JNIEnv *env, jstring s) {
    if (!s) return @"";
    const jchar *chars = (*env)->GetStringChars(env, s, NULL);
    if (!chars) return @"";
    NSString *r = [[NSString alloc] initWithCharacters:chars length:(NSUInteger)(*env)->GetStringLength(env, s)];
    (*env)->ReleaseStringChars(env, s, chars);
    return r;
}

static jstring toJava(JNIEnv *env, NSString *string) {
    NSUInteger length = string.length;
    if (length > INT32_MAX) return NULL;
    jchar *chars = malloc(MAX(length, 1) * sizeof(jchar));
    if (!chars) return NULL;
    [string getCharacters:chars range:NSMakeRange(0, length)];
    jstring result = (*env)->NewString(env, chars, (jsize)length);
    free(chars);
    return result;
}

@interface WkFlippedView : NSView
@end
static BOOL gOverlayActive = NO;
@implementation WkFlippedView
- (BOOL)isFlipped { return YES; }
- (NSView *)hitTest:(NSPoint)p { return gOverlayActive ? nil : [super hitTest:p]; }
@end

@interface WkHost : NSObject <WKScriptMessageHandler, WKNavigationDelegate>
@property(nonatomic) jlong handle;
@property(nonatomic) NSInteger navigationMode;
@property(nonatomic) jobject listener;
@property(nonatomic, strong) WkFlippedView *clip;
@property(nonatomic, strong) WKWebView *web;
@property(nonatomic, weak) NSWindow *window;
@property(nonatomic, strong) NSWindow *ownedWindow;
@end

static NSMutableDictionary<NSNumber *, WkHost *> *gHosts;
static atomic_llong gNextHandle = 1;

static BOOL beginCallback(JNIEnv *env, jobject listener) {
    if (!env || !listener) return NO;
    if ((*env)->PushLocalFrame(env, 8) == JNI_OK) return YES;
    if ((*env)->ExceptionCheck(env)) (*env)->ExceptionClear(env);
    return NO;
}

static void endCallback(JNIEnv *env) {
    if ((*env)->ExceptionCheck(env)) (*env)->ExceptionClear(env);
    (*env)->PopLocalFrame(env, NULL);
}

static void emit(WkHost *h, NSString *kind, NSString *payload) {
    JNIEnv *env = envForThread();
    jobject l = h ? h.listener : NULL;
    if (!beginCallback(env, l)) return;
    jclass cls = (*env)->GetObjectClass(env, l);
    jmethodID m = cls ? (*env)->GetMethodID(env, cls, "onEvent", "(JLjava/lang/String;Ljava/lang/String;)V") : NULL;
    if (m) {
        jstring k = toJava(env, kind);
        jstring p = k ? toJava(env, payload ?: @"") : NULL;
        if (k && p) (*env)->CallVoidMethod(env, l, m, h.handle, k, p);
    }
    endCallback(env);
}

@implementation WkHost
- (void)userContentController:(WKUserContentController *)c didReceiveScriptMessage:(WKScriptMessage *)message {
    if (!message.frameInfo.isMainFrame) return;
    id body = message.body;
    NSString *s;
    if ([body isKindOfClass:NSString.class]) s = body;
    else {
        NSData *d = [NSJSONSerialization dataWithJSONObject:body options:NSJSONWritingFragmentsAllowed error:NULL];
        s = d ? [[NSString alloc] initWithData:d encoding:NSUTF8StringEncoding] : [body description];
    }
    emit(self, @"message", s);
}
- (void)webView:(WKWebView *)webView decidePolicyForNavigationAction:(WKNavigationAction *)action
 decisionHandler:(void (^)(WKNavigationActionPolicy))decide {
    NSURL *url = action.request.URL;
    NSString *scheme = url.scheme.lowercaseString;
    BOOL web = ([scheme isEqualToString:@"http"] || [scheme isEqualToString:@"https"])
        && url.host.length > 0 && url.user == nil && url.password == nil;
    BOOL export = [url.absoluteString isEqualToString:@"about:blank"];
    BOOL permitted = self.navigationMode == 0 || (self.navigationMode == 1 ? web : export);
    decide(permitted ? WKNavigationActionPolicyAllow : WKNavigationActionPolicyCancel);
    if (!permitted && action.targetFrame.isMainFrame) {
        emit(self, @"error", @"导航地址不受支持");
    }
}

- (void)webView:(WKWebView *)webView didFinishNavigation:(WKNavigation *)navigation {
    emit(self, @"loaded", webView.title ?: @"");
}
- (void)webView:(WKWebView *)webView didFailProvisionalNavigation:(WKNavigation *)navigation withError:(NSError *)error {
    emit(self, @"error", error.localizedDescription);
}
- (void)webView:(WKWebView *)webView didFailNavigation:(WKNavigation *)navigation withError:(NSError *)error {
    emit(self, @"error", error.localizedDescription);
}
- (void)webViewWebContentProcessDidTerminate:(WKWebView *)webView {
    emit(self, @"terminated", @"");
}
@end

static NSString *const kBridgeShim =
    @"window.kmpJsBridge={_cb:{},_n:0,callNative:function(m,p,cb){var id=++this._n;if(cb)this._cb[id]=cb;"
     "window.webkit.messageHandlers.bridge.postMessage(JSON.stringify({method:m,params:p,id:id}));},"
     "_reply:function(id,v){var f=this._cb[id];delete this._cb[id];if(f)f(v);}};";

static NSWindow *findWindow(NSString *title) {
    for (NSWindow *w in NSApp.windows) {
        if ([w.title isEqualToString:title]) return w;
    }
    return nil;
}

@interface WkWebViewImpl : WKWebView
@property(nonatomic, weak) WkHost *host;
@end
@implementation WkWebViewImpl
- (BOOL)becomeFirstResponder {
    BOOL ok = [super becomeFirstResponder];
    if (ok && self.host) emit(self.host, @"webFocus", @"true");
    return ok;
}
- (BOOL)resignFirstResponder {
    BOOL ok = [super resignFirstResponder];
    if (ok && self.host) emit(self.host, @"webFocus", @"false");
    return ok;
}
@end

static WKWebView *makeWebView(WkHost *h) {
    WKWebViewConfiguration *cfg = [WKWebViewConfiguration new];
    cfg.websiteDataStore = WKWebsiteDataStore.nonPersistentDataStore;
    WKUserScript *shim = [[WKUserScript alloc] initWithSource:kBridgeShim
                                                injectionTime:WKUserScriptInjectionTimeAtDocumentStart
                                             forMainFrameOnly:YES];
    [cfg.userContentController addUserScript:shim];
    [cfg.userContentController addScriptMessageHandler:h name:@"bridge"];
    WkWebViewImpl *web = [[WkWebViewImpl alloc] initWithFrame:NSMakeRect(0, 0, 100, 100) configuration:cfg];
    web.host = h;
    web.navigationDelegate = h;
    return web;
}

static WkHost *hostFor(jlong handle) { return gHosts[@(handle)]; }

JNIEXPORT jlong JNICALL JFN(create)(JNIEnv *env, jclass cls, jstring title, jobject listener, jboolean above) {
    @autoreleasepool {
        NSString *t = toNs(env, title);
        if ((*env)->ExceptionCheck(env)) return 0;
        jobject gl = (*env)->NewGlobalRef(env, listener);
        if (!gl) return 0;
        jlong handle = atomic_fetch_add_explicit(&gNextHandle, 1, memory_order_relaxed);
        dispatch_async(dispatch_get_main_queue(), ^{
            if (!gHosts) gHosts = [NSMutableDictionary new];
            WkHost *h = [WkHost new];
            h.handle = handle;
            h.listener = gl;
            gHosts[@(handle)] = h;
            NSWindow *w = findWindow(t);
            if (!w) { emit(h, @"error", [@"window not found: " stringByAppendingString:t]); return; }
            h.window = w;
            h.clip = [[WkFlippedView alloc] initWithFrame:NSZeroRect];
            h.clip.wantsLayer = YES;
            h.clip.layer.masksToBounds = YES;
            h.clip.hidden = YES;
            h.web = makeWebView(h);
            h.web.autoresizingMask = NSViewWidthSizable | NSViewHeightSizable;
            [h.clip addSubview:h.web];
            NSView *content = w.contentView;
            if (above) {
                [content addSubview:h.clip positioned:NSWindowAbove relativeTo:nil];
            } else {
                // AWTView 与 Skia 层保持透明时，WKWebView 通过画布孔位显示。
                content.wantsLayer = YES;
                content.layer.opaque = NO;
                content.layer.backgroundColor = NSColor.clearColor.CGColor;
                // 命中测试按 NSView 层级先询问 WK，图层仍处于 Compose 画布下方。
                [content addSubview:h.clip positioned:NSWindowAbove relativeTo:nil];
                h.clip.layer.zPosition = -1;
            }
            emit(h, @"created", [NSString stringWithFormat:@"content=%@", NSStringFromClass(content.class)]);
        });
        return handle;
    }
}

JNIEXPORT jlong JNICALL JFN(createOffscreen)(JNIEnv *env, jclass cls, jint width, jint height, jobject listener) {
    @autoreleasepool {
        if (width < 1 || height < 1 || width > 4096 || height > 4096) return 0;
        jobject gl = (*env)->NewGlobalRef(env, listener);
        if (!gl) return 0;
        jlong handle = atomic_fetch_add_explicit(&gNextHandle, 1, memory_order_relaxed);
        dispatch_async(dispatch_get_main_queue(), ^{
            if (!gHosts) gHosts = [NSMutableDictionary new];
            WkHost *h = [WkHost new];
            h.handle = handle;
            h.listener = gl;
            gHosts[@(handle)] = h;
            [NSApplication sharedApplication];
            NSWindow *w = [[NSWindow alloc] initWithContentRect:NSMakeRect(-30000, -30000, width, height)
                                                      styleMask:NSWindowStyleMaskBorderless
                                                        backing:NSBackingStoreBuffered
                                                          defer:NO];
            w.releasedWhenClosed = NO;
            w.excludedFromWindowsMenu = YES;
            w.ignoresMouseEvents = YES;
            h.ownedWindow = w;
            h.window = w;
            h.web = makeWebView(h);
            h.web.frame = NSMakeRect(0, 0, width, height);
            w.contentView = h.web;
            [w orderBack:nil];
            emit(h, @"created", [NSString stringWithFormat:@"offscreen scale=%.1f", w.backingScaleFactor]);
        });
        return handle;
    }
}

JNIEXPORT void JNICALL JFN(destroy)(JNIEnv *env, jclass cls, jlong handle) {
    @autoreleasepool {
        dispatch_async(dispatch_get_main_queue(), ^{
            WkHost *h = hostFor(handle);
            if (!h) return;
            [gHosts removeObjectForKey:@(handle)];
            jobject listener = h.listener;
            h.listener = NULL;
            [h.web stopLoading];
            h.web.navigationDelegate = nil;
            [h.web.configuration.userContentController removeScriptMessageHandlerForName:@"bridge"];
            [h.clip removeFromSuperview];
            [h.ownedWindow close];
            JNIEnv *e = envForThread();
            if (e && listener) (*e)->DeleteGlobalRef(e, listener);
        });
    }
}

JNIEXPORT void JNICALL JFN(setBounds)(JNIEnv *env, jclass cls, jlong handle, jdouble x, jdouble y, jdouble w, jdouble height) {
    @autoreleasepool {
        dispatch_async(dispatch_get_main_queue(), ^{
            WkHost *host = hostFor(handle);
            NSView *content = host.clip.superview;
            if (!content) return;
            if (!isfinite(x) || !isfinite(y) || !isfinite(w) || !isfinite(height) || w <= 0 || height <= 0) {
                host.clip.hidden = YES;
                return;
            }
            CGFloat originY = content.isFlipped ? y : NSHeight(content.bounds) - y - height;
            [CATransaction begin];
            [CATransaction setDisableActions:YES];
            host.clip.frame = NSMakeRect(x, originY, w, height);
            host.web.frame = host.clip.bounds;
            host.clip.hidden = NO;
            [CATransaction commit];
        });
    }
}

JNIEXPORT void JNICALL JFN(loadHtml)(JNIEnv *env, jclass cls, jlong handle, jstring html) {
    @autoreleasepool {
        NSString *s = toNs(env, html);
        dispatch_async(dispatch_get_main_queue(), ^{
            WkHost *h = hostFor(handle);
            [h.web loadHTMLString:s baseURL:nil];
        });
    }
}

JNIEXPORT void JNICALL JFN(loadWebUrl)(JNIEnv *env, jclass cls, jlong handle, jstring input) {
    @autoreleasepool {
        NSString *text = toNs(env, input);
        dispatch_async(dispatch_get_main_queue(), ^{
            WkHost *h = hostFor(handle);
            NSURL *url = [NSURL URLWithString:text];
            if (!url) { emit(h, @"error", @"网址格式无效"); return; }
            h.navigationMode = 1;
            [h.web loadRequest:[NSURLRequest requestWithURL:url]];
        });
    }
}

JNIEXPORT void JNICALL JFN(loadExportHtml)(JNIEnv *env, jclass cls, jlong handle, jstring html) {
    @autoreleasepool {
        NSString *text = toNs(env, html);
        dispatch_async(dispatch_get_main_queue(), ^{
            WkHost *h = hostFor(handle);
            h.navigationMode = 2;
            [h.web loadHTMLString:text baseURL:nil];
        });
    }
}

JNIEXPORT void JNICALL JFN(pdf)(JNIEnv *env, jclass cls, jlong handle, jint reqId,
                              jdouble x, jdouble y, jdouble width, jdouble height) {
    @autoreleasepool {
        dispatch_async(dispatch_get_main_queue(), ^{
            WkHost *h = hostFor(handle);
            WKPDFConfiguration *configuration = [WKPDFConfiguration new];
            configuration.rect = CGRectMake(x, y, width, height);
            [h.web createPDFWithConfiguration:configuration completionHandler:^(NSData *data, NSError *error) {
                if (error || !data.length || data.length > 32 * 1024 * 1024) {
                    emit(h, [NSString stringWithFormat:@"pdfError:%d", reqId], error.localizedDescription ?: @"PDF 输出无效");
                } else {
                    emit(h, [NSString stringWithFormat:@"pdf:%d", reqId], [data base64EncodedStringWithOptions:0]);
                }
            }];
        });
    }
}

JNIEXPORT jstring JNICALL JFN(extractPdfText)(JNIEnv *env, jclass cls, jstring input, jint maximum) {
    @autoreleasepool {
        PDFDocument *document = [[PDFDocument alloc] initWithURL:[NSURL fileURLWithPath:toNs(env, input)]];
        if (!document || document.isLocked || maximum <= 0) return NULL;
        NSMutableString *output = [NSMutableString string];
        for (NSUInteger index = 0; index < document.pageCount; index++) {
            @autoreleasepool {
                NSString *text = [document pageAtIndex:index].string ?: @"";
                if (output.length + text.length + 1 > (NSUInteger)maximum) return NULL;
                if (index > 0) [output appendString:@"\n"];
                [output appendString:text];
            }
        }
        return toJava(env, output);
    }
}

JNIEXPORT jboolean JNICALL JFN(joinPdfPages)(JNIEnv *env, jclass cls, jobjectArray paths, jstring target) {
    @autoreleasepool {
        PDFDocument *output = [PDFDocument new];
        jsize length = (*env)->GetArrayLength(env, paths);
        for (jsize index = 0; index < length; index++) {
            jstring path = (*env)->GetObjectArrayElement(env, paths, index);
            NSURL *url = [NSURL fileURLWithPath:toNs(env, path)];
            (*env)->DeleteLocalRef(env, path);
            PDFDocument *part = [[PDFDocument alloc] initWithURL:url];
            if (!part || part.pageCount == 0) return JNI_FALSE;
            for (NSUInteger page = 0; page < part.pageCount; page++) {
                [output insertPage:[part pageAtIndex:page] atIndex:output.pageCount];
            }
        }
        return output.pageCount > 0 && [output writeToURL:[NSURL fileURLWithPath:toNs(env, target)]]
            ? JNI_TRUE : JNI_FALSE;
    }
}

JNIEXPORT void JNICALL JFN(loadFile)(JNIEnv *env, jclass cls, jlong handle, jstring path, jstring readDir) {
    @autoreleasepool {
        NSString *p = toNs(env, path), *d = toNs(env, readDir);
        dispatch_async(dispatch_get_main_queue(), ^{
            WkHost *h = hostFor(handle);
            [h.web loadFileURL:[NSURL fileURLWithPath:p] allowingReadAccessToURL:[NSURL fileURLWithPath:d isDirectory:YES]];
        });
    }
}

JNIEXPORT void JNICALL JFN(eval)(JNIEnv *env, jclass cls, jlong handle, jint reqId, jstring js) {
    @autoreleasepool {
        NSString *s = toNs(env, js);
        dispatch_async(dispatch_get_main_queue(), ^{
            WkHost *h = hostFor(handle);
            [h.web evaluateJavaScript:s completionHandler:^(id result, NSError *error) {
                NSString *out;
                if (error) {
                    emit(h, [NSString stringWithFormat:@"evalError:%d", reqId], error.localizedDescription);
                    return;
                }
                if (!result || result == NSNull.null) out = @"null";
                else if ([result isKindOfClass:NSString.class]) out = result;
                else if ([NSJSONSerialization isValidJSONObject:result]) {
                    out = [[NSString alloc] initWithData:[NSJSONSerialization dataWithJSONObject:result options:0 error:NULL]
                                                encoding:NSUTF8StringEncoding];
                } else out = [result description];
                emit(h, [NSString stringWithFormat:@"eval:%d", reqId], out);
            }];
        });
    }
}

static CGImageRef copyAtScale(NSImage *image, size_t width, size_t height) {
    if (!image) return NULL;
    CGImageRef original = [image CGImageForProposedRect:NULL context:nil hints:nil];
    if (!original) return NULL;
    if (CGImageGetWidth(original) == width && CGImageGetHeight(original) == height) return CGImageRetain(original);
    CGColorSpaceRef space = CGColorSpaceCreateDeviceRGB();
    CGContextRef context = CGBitmapContextCreate(NULL, width, height, 8, 0, space, (CGBitmapInfo)kCGImageAlphaPremultipliedLast);
    CGColorSpaceRelease(space);
    if (!context) return NULL;
    CGContextDrawImage(context, CGRectMake(0, 0, width, height), original);
    CGImageRef scaled = CGBitmapContextCreateImage(context);
    CGContextRelease(context);
    return scaled;
}

JNIEXPORT void JNICALL JFN(snapshot)(JNIEnv *env, jclass cls, jlong handle, jint reqId, jdouble x, jdouble y, jdouble w, jdouble hgt) {
    @autoreleasepool {
        dispatch_async(dispatch_get_main_queue(), ^{
            WkHost *h = hostFor(handle);
            if (!h.web) return;
            if (!isfinite(x) || !isfinite(y) || !isfinite(w) || !isfinite(hgt) ||
                w < 1 || hgt < 1 || w > 4096 || hgt > 4096) {
                emit(h, [NSString stringWithFormat:@"snapshotError:%d", reqId], @"Invalid snapshot bounds");
                return;
            }
            WKSnapshotConfiguration *c = [WKSnapshotConfiguration new];
            c.rect = NSMakeRect(x, y, w, hgt);
            c.snapshotWidth = @(w * 2.0 / MAX(1.0, h.window.backingScaleFactor));
            if (@available(macOS 10.15, *)) c.afterScreenUpdates = YES;
            CFTimeInterval t0 = CACurrentMediaTime();
            [h.web takeSnapshotWithConfiguration:c completionHandler:^(NSImage *img, NSError *error) {
                if (!h.listener) return;
                size_t width = (size_t)llround(w * 2.0), height = (size_t)llround(hgt * 2.0);
                CGImageRef cg = copyAtScale(img, width, height);
                if (!cg) {
                    emit(h, [NSString stringWithFormat:@"snapshotError:%d", reqId], error.localizedDescription ?: @"Empty snapshot");
                    return;
                }
                NSBitmapImageRep *rep = [[NSBitmapImageRep alloc] initWithCGImage:cg];
                CGImageRelease(cg);
                NSData *png = [rep representationUsingType:NSBitmapImageFileTypePNG properties:@{}];
                if (!png.length || png.length > INT32_MAX) {
                    emit(h, [NSString stringWithFormat:@"snapshotError:%d", reqId], @"PNG encoding failed");
                    return;
                }
                JNIEnv *e = envForThread();
                jobject l = h.listener;
                if (!beginCallback(e, l)) return;
                jclass lc = (*e)->GetObjectClass(e, l);
                jmethodID m = lc ? (*e)->GetMethodID(e, lc, "onSnapshot", "(JI[BIID)V") : NULL;
                jbyteArray arr = m ? (*e)->NewByteArray(e, (jsize)png.length) : NULL;
                if (arr) {
                    (*e)->SetByteArrayRegion(e, arr, 0, (jsize)png.length, png.bytes);
                    double ms = (CACurrentMediaTime() - t0) * 1000.0;
                    if (!(*e)->ExceptionCheck(e))
                        (*e)->CallVoidMethod(e, l, m, h.handle, reqId, arr, (jint)width, (jint)height, ms);
                }
                endCallback(e);
            }];
        });
    }
}

JNIEXPORT void JNICALL JFN(setOverlayActive)(JNIEnv *env, jclass cls, jboolean active) {
    @autoreleasepool {
        dispatch_async(dispatch_get_main_queue(), ^{ gOverlayActive = active; });
    }
}
