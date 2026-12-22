package io.github.gloriagem91081_arch.spotifybannerhide;
import android.app.Activity;
import android.content.Context;
import android.content.res.Resources;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.TextView;
import android.widget.Toast;
import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;
public class MainHook extends XposedModule {
    private static class Saved {
        int visibility;
        int height;
        int minHeight;
        int padL, padT, padR, padB;
        boolean hasMargins;
        int mL, mT, mR, mB;
    }
    private volatile View decorView;
    private volatile long lastBlockedAt;
    private volatile int navBaselineHeight;
    private volatile boolean enforcing;
    private final WeakHashMap<View, Saved> saved = new WeakHashMap<View, Saved>();
    private final WeakHashMap<TextView, List<View>> collapsedByText = new WeakHashMap<TextView, List<View>>();
    private final ThreadLocal<Boolean> applying = new ThreadLocal<Boolean>();

    private boolean match(Object o) {
        if (o == null) return false;
        String s = o.toString();
        String l = s.toLowerCase();
        return l.contains("slow connection") || s.contains("連接緩慢") || s.contains("连接缓慢")
            || l.contains("connection is slow") || l.contains("slow network");
    }

    private void collapseView(View v) {
        if (Boolean.TRUE.equals(applying.get())) return;
        applying.set(Boolean.TRUE);
        try {
            if (!saved.containsKey(v)) {
                Saved s = new Saved();
                s.visibility = v.getVisibility();
                s.minHeight = v.getMinimumHeight();
                s.padL = v.getPaddingLeft(); s.padT = v.getPaddingTop();
                s.padR = v.getPaddingRight(); s.padB = v.getPaddingBottom();
                ViewGroup.LayoutParams lp = v.getLayoutParams();
                s.height = (lp != null) ? lp.height : ViewGroup.LayoutParams.WRAP_CONTENT;
                if (lp instanceof ViewGroup.MarginLayoutParams) {
                    ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) lp;
                    s.hasMargins = true;
                    s.mL = mlp.leftMargin; s.mT = mlp.topMargin;
                    s.mR = mlp.rightMargin; s.mB = mlp.bottomMargin;
                }
                saved.put(v, s);
            }
            v.setVisibility(View.GONE);
            v.setMinimumHeight(0);
            v.setPadding(v.getPaddingLeft(), 0, v.getPaddingRight(), 0);
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            if (lp != null) {
                lp.height = 0;
                if (lp instanceof ViewGroup.MarginLayoutParams) {
                    ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) lp;
                    mlp.topMargin = 0;
                    mlp.bottomMargin = 0;
                }
                v.setLayoutParams(lp);
            }
            Object p = v.getParent();
            if (p instanceof ViewGroup) ((ViewGroup) p).requestLayout();
        } catch (Throwable ignored) {} finally { applying.set(Boolean.FALSE); }
    }

    private boolean isIndicator(View v) {
        try { return v.getId() != View.NO_ID && "limited_experience_indicator_container".equals(v.getResources().getResourceEntryName(v.getId())); } catch (Throwable t) { return false; }
    }
    private void syncCollapse(View v, String where) {
        long t0 = System.nanoTime();
        collapseView(v);
        long dtUs = (System.nanoTime() - t0) / 1000;
        try { log(4, "SpFix", "sync collapse via " + where + " at=" + System.currentTimeMillis() + " dtUs=" + dtUs + " vis=" + v.getVisibility() + " h=" + v.getHeight()); } catch (Throwable ignored) {}
    }

    private void restoreView(View v) {
        try {
            Saved s = saved.remove(v);
            if (s == null) return;
            v.setMinimumHeight(s.minHeight);
            v.setPadding(s.padL, s.padT, s.padR, s.padB);
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            if (lp != null) {
                lp.height = s.height;
                if (s.hasMargins && lp instanceof ViewGroup.MarginLayoutParams) {
                    ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) lp;
                    mlp.leftMargin = s.mL; mlp.topMargin = s.mT;
                    mlp.rightMargin = s.mR; mlp.bottomMargin = s.mB;
                }
                v.setLayoutParams(lp);
            }
            v.setVisibility(s.visibility);
            Object p = v.getParent();
            if (p instanceof ViewGroup) ((ViewGroup) p).requestLayout();
            v.requestLayout();
        } catch (Throwable ignored) {}
    }

    private void doCollapse(final TextView tv) {
        try {
            List<View> list = collapsedByText.get(tv);
            if (list == null) {
                list = new ArrayList<View>();
                collapsedByText.put(tv, list);
            }
            if (!list.contains(tv)) list.add(tv);
            collapseView(tv);
            Object p = tv.getParent();
            int depth = 0;
            while (p instanceof ViewGroup && depth < 3) {
                ViewGroup vg = (ViewGroup) p;
                int h = vg.getHeight();
                // Only collapse small banner-like containers, never large/root layouts.
                if (vg.getChildCount() <= 3 && h > 0 && h < 260) {
                    if (!list.contains(vg)) list.add(vg);
                    collapseView(vg);
                    log(4, "SpFix", "collapsed container " + vg.getClass().getName() + " h=" + h + " -> 0");
                }
                p = vg.getParent();
                depth++;
            }
            log(4, "SpFix", "collapsed banner views=" + list.size());
        } catch (Throwable ignored) {}
    }

    private void hideBanner(final TextView tv) {
        try {
            // Immediate collapse so no spacer frame is shown, then again after
            // layout in case the container had no measured height yet.
            doCollapse(tv);
            tv.post(new Runnable() {
                @Override public void run() { doCollapse(tv); }
            });
            final ViewTreeObserver vto = tv.getViewTreeObserver();
            if (vto != null && vto.isAlive()) {
                vto.addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override public void onGlobalLayout() {
                        try {
                            ViewTreeObserver o = tv.getViewTreeObserver();
                            if (o != null && o.isAlive()) o.removeOnGlobalLayoutListener(this);
                        } catch (Throwable ignored) {}
                        if (match(tv.getText())) doCollapse(tv);
                    }
                });
            }
        } catch (Throwable ignored) {}
    }

    private void restoreBanner(final TextView tv) {
        try {
            final List<View> list = collapsedByText.remove(tv);
            if (list == null || list.isEmpty()) return;
            Runnable r = new Runnable() {
                @Override public void run() {
                    // Restore containers first, then the text view itself.
                    for (int i = list.size() - 1; i >= 0; i--) restoreView(list.get(i));
                    log(4, "SpFix", "restored banner views=" + list.size());
                }
            };
            if (tv.getHandler() != null) tv.post(r); else r.run();
        } catch (Throwable ignored) {}
    }

    private void scanBottom(View v, int depth) {
        try {
            int[] loc = new int[2];
            v.getLocationOnScreen(loc);
            int top = loc[1], bottom = top + v.getHeight();
            String id = "";
            try { if (v.getId() != View.NO_ID) id = v.getResources().getResourceEntryName(v.getId()); } catch (Throwable ignored) {}
            if ((bottom > 2000 && top > 1500 && v.getHeight() > 0) || id.contains("navigation") || id.contains("toast") || id.contains("bottom")) {
                int cc = (v instanceof ViewGroup) ? ((ViewGroup) v).getChildCount() : -1;
                log(4, "SpFix", "scan d=" + depth + " " + v.getClass().getName() + " id=" + id
                    + " bounds=[" + loc[0] + "," + top + "][" + (loc[0] + v.getWidth()) + "," + bottom + "]"
                    + " h=" + v.getHeight() + " children=" + cc + " vis=" + v.getVisibility()
                    + " padB=" + v.getPaddingBottom());
            }
            if (v instanceof ViewGroup) {
                ViewGroup vg = (ViewGroup) v;
                for (int i = 0; i < vg.getChildCount(); i++) scanBottom(vg.getChildAt(i), depth + 1);
            }
        } catch (Throwable ignored) {}
    }
    private View findByIdName(View v, String name) {
        try {
            if (v.getId() != View.NO_ID && name.equals(v.getResources().getResourceEntryName(v.getId()))) return v;
        } catch (Throwable ignored) {}
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                View r = findByIdName(vg.getChildAt(i), name);
                if (r != null) return r;
            }
        }
        return null;
    }
    private void enforceNavHeight() {
        try {
            View d = decorView;
            if (d == null) return;
            View nav = findByIdName(d, "navigation_bar");
            if (nav == null) return;
            // limited_experience_indicator_container is the slow-connection
            // banner layer below navigation_bar (measured h=82 at
            // [0,2318][1080,2400]). Collapse it whenever present; do not
            // depend on Resources timing, text may be cached empty.
            View indicator = findByIdName(d, "limited_experience_indicator_container");
            if (indicator != null && indicator.getHeight() > 0) {
                int[] iloc = new int[2]; indicator.getLocationOnScreen(iloc);
                log(4, "SpFix", "collapsing limited_experience_indicator_container bounds=[" + iloc[0] + "," + iloc[1] + "][" + (iloc[0]+indicator.getWidth()) + "," + (iloc[1]+indicator.getHeight()) + "] h=" + indicator.getHeight());
                collapseView(indicator);
            }
            int h = nav.getHeight();
            boolean bannerActive = System.currentTimeMillis() - lastBlockedAt < 15000;
            if (h > 80 && h < 220 && !bannerActive && h != navBaselineHeight) {
                navBaselineHeight = h;
                log(4, "SpFix", "nav baseline h=" + h);
            }
            if (navBaselineHeight == 0) {
                navBaselineHeight = Math.round(48 * nav.getResources().getDisplayMetrics().density);
                log(4, "SpFix", "nav baseline default h=" + navBaselineHeight);
            }
            if (bannerActive) {
                int[] nloc = new int[2]; nav.getLocationOnScreen(nloc);
                int navBottom = nloc[1] + h;
                int screenH = nav.getResources().getDisplayMetrics().heightPixels;
                Object parent = nav.getParent();
                if (navBottom < screenH - 4 && parent instanceof ViewGroup) {
                    ViewGroup pg = (ViewGroup) parent;
                    for (int i = 0; i < pg.getChildCount(); i++) {
                        View child = pg.getChildAt(i);
                        if (child == nav || child.getHeight() <= 0) continue;
                        int[] cloc = new int[2]; child.getLocationOnScreen(cloc);
                        String cid = "";
                        try { if (child.getId() != View.NO_ID) cid = child.getResources().getResourceEntryName(child.getId()); } catch (Throwable ignored) {}
                        log(4, "SpFix", "nav sibling " + child.getClass().getName() + " id=" + cid + " bounds=[" + cloc[0] + "," + cloc[1] + "][" + (cloc[0]+child.getWidth()) + "," + (cloc[1]+child.getHeight()) + "] h=" + child.getHeight());
                        if (cloc[1] >= navBottom - 4 && child.getHeight() < 400
                                && !cid.contains("gradient") && !cid.contains("inset") && !cid.contains("barrier")) {
                            log(4, "SpFix", "collapsing banner sibling id=" + cid + " h=" + child.getHeight());
                            collapseView(child);
                        }
                    }
                }
            }
            if (bannerActive && navBaselineHeight > 0 && h > navBaselineHeight) {
                int[] loc = new int[2]; nav.getLocationOnScreen(loc);
                log(4, "SpFix", "nav expanded bounds=[" + loc[0] + "," + loc[1] + "][" + (loc[0]+nav.getWidth()) + "," + (loc[1]+h) + "] h=" + h + " baseline=" + navBaselineHeight + " collapsing banner section");
                ViewGroup.LayoutParams lp = nav.getLayoutParams();
                if (lp != null) { lp.height = navBaselineHeight; nav.setLayoutParams(lp); }
                nav.setMinimumHeight(0);
                if (nav instanceof ViewGroup) ((ViewGroup) nav).setClipChildren(true);
                Object p = nav.getParent();
                if (p instanceof ViewGroup) ((ViewGroup) p).requestLayout();
                nav.requestLayout();
            } else if (bannerActive) {
                int[] loc = new int[2]; nav.getLocationOnScreen(loc);
                log(4, "SpFix", "nav check bounds=[" + loc[0] + "," + loc[1] + "][" + (loc[0]+nav.getWidth()) + "," + (loc[1]+h) + "] h=" + h + " baseline=" + navBaselineHeight);
            }
        } catch (Throwable t) { try { log(6, "SpFix", "enforce failed", t); } catch (Throwable ignored) {} }
    }
    private void scheduleEnforce() {
        if (enforcing) return;
        enforcing = true;
        try {
            final Handler h = new Handler(Looper.getMainLooper());
            h.post(new Runnable() {
                int n = 0;
                @Override public void run() {
                    enforceNavHeight();
                    if (++n < 240) h.postDelayed(this, 500);
                    else enforcing = false;
                }
            });
        } catch (Throwable ignored) { enforcing = false; }
    }
    private void scheduleScan() {
        try {
            Handler h = new Handler(Looper.getMainLooper());
            long[] delays = {600, 3000, 8000};
            for (final long delay : delays) {
                h.postDelayed(new Runnable() {
                    @Override public void run() {
                        View d = decorView;
                        log(4, "SpFix", "scan start delay=" + delay + " decor=" + (d != null));
                        if (d != null) scanBottom(d, 0);
                        log(4, "SpFix", "scan end delay=" + delay);
                    }
                }, delay);
            }
        } catch (Throwable ignored) {}
    }

    @Override public void onModuleLoaded(ModuleLoadedParam param) {
        try { log(4, "SpFix", "loaded " + param.getProcessName()); } catch (Throwable ignored) {}
    }
    @Override public void onPackageReady(PackageReadyParam param) {
        try {
            if (!"com.spotify.music".equals(param.getPackageName())) return;
            final ClassLoader cl = param.getClassLoader();
            try {
                Method m = Activity.class.getDeclaredMethod("onResume");
                hook(m).intercept(new XposedInterface.Hooker() {
                    @Override public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        Object r = chain.proceed();
                        try {
                            Activity a = (Activity) chain.getThisObject();
                            decorView = a.getWindow().getDecorView();
                            log(4, "SpFix", "decor captured " + a.getClass().getName());
                            scheduleScan(); scheduleEnforce();
                        } catch (Throwable ignored) {}
                        return r;
                    }
                });
                log(4, "SpFix", "hooked Activity.onResume");
            } catch (Throwable t) { try { log(6, "SpFix", "activity hook failed", t); } catch (Throwable ignored) {} }
            try {
                Method m = Toast.class.getDeclaredMethod("makeText", Context.class, CharSequence.class, int.class);
                hook(m).intercept(new XposedInterface.Hooker() {
                    @Override public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        List<Object> args = chain.getArgs();
                        if (args.size() > 1 && match(args.get(1))) {
                            log(4, "SpFix", "blocked toast: " + args.get(1));
                            return Toast.makeText((Context) args.get(0), "", Toast.LENGTH_SHORT);
                        }
                        return chain.proceed();
                    }
                });
                log(4, "SpFix", "hooked Toast.makeText");
            } catch (Throwable t) { try { log(6, "SpFix", "toast hook failed", t); } catch (Throwable ignored) {} }
            try {
                Method m = TextView.class.getDeclaredMethod("setText", CharSequence.class, TextView.BufferType.class);
                hook(m).intercept(new XposedInterface.Hooker() {
                    @Override public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        List<Object> args = chain.getArgs();
                        Object result = chain.proceed();
                        TextView tv = (TextView) chain.getThisObject();
                        if (args.size() > 0 && match(args.get(0))) {
                            log(4, "SpFix", "banner text detected: " + args.get(0));
                            hideBanner(tv);
                        } else if (collapsedByText.containsKey(tv)) {
                            log(4, "SpFix", "banner text changed, restoring layout");
                            restoreBanner(tv);
                        }
                        return result;
                    }
                });
                log(4, "SpFix", "hooked TextView.setText");
            } catch (Throwable t) { try { log(6, "SpFix", "textview hook failed", t); } catch (Throwable ignored) {} }
            try {
                Class<?> sb = Class.forName("com.google.android.material.snackbar.Snackbar", false, cl);
                Method show = sb.getDeclaredMethod("show");
                hook(show).intercept(new XposedInterface.Hooker() {
                    @Override public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        try {
                            Object self = chain.getThisObject();
                            Method gv = self.getClass().getMethod("getView");
                            View v = (View) gv.invoke(self);
                            if (containsMatch(v)) {
                                log(4, "SpFix", "blocked snackbar show");
                                return null;
                            }
                        } catch (Throwable ignored) {}
                        return chain.proceed();
                    }
                });
                log(4, "SpFix", "hooked Snackbar.show");
            } catch (Throwable t) { try { log(4, "SpFix", "no Snackbar class: " + t); } catch (Throwable ignored) {} }

            // Compose stringResource() goes through Resources, not TextView.
            try {
                String[][] sigs = {{"getString"},{"getText"}};
                for (Method m : Resources.class.getDeclaredMethods()) {
                    String n = m.getName();
                    if (!(n.equals("getString") || n.equals("getText") || n.equals("getQuantityString") || n.equals("getQuantityText"))) continue;
                    final String mn = n;
                    try {
                        hook(m).intercept(new XposedInterface.Hooker() {
                            @Override public Object intercept(XposedInterface.Chain chain) throws Throwable {
                                Object r = chain.proceed();
                                if (r != null && match(r)) {
                                    log(4, "SpFix", "blocked Resources." + mn + ": " + r);
                                    long now = System.currentTimeMillis();
                                    lastBlockedAt = now; scheduleScan(); scheduleEnforce();
                                    return "";
                                }
                                return r;
                            }
                        });
                        log(4, "SpFix", "hooked Resources." + mn + " " + m.getParameterTypes().length);
                    } catch (Throwable t) { try { log(6, "SpFix", "resources hook failed " + mn, t); } catch (Throwable ignored) {} }
                }
            } catch (Throwable t) { try { log(6, "SpFix", "resources hook failed", t); } catch (Throwable ignored) {} }

            // Compose Text composables: replace matching String/CharSequence args.
            try {
                String[] classes = {
                    "androidx.compose.material3.TextKt",
                    "androidx.compose.material.TextKt",
                    "androidx.compose.foundation.text.BasicTextKt",
                    "androidx.compose.foundation.text.CoreTextKt"
                };
                for (String cn : classes) {
                    try {
                        Class<?> c = Class.forName(cn, false, cl);
                        int cnt = 0;
                        for (Method m : c.getDeclaredMethods()) {
                            boolean hasStr = false;
                            for (Class<?> pt : m.getParameterTypes()) if (pt == String.class || pt == CharSequence.class) hasStr = true;
                            if (!hasStr) continue;
                            final String label = cn + "." + m.getName();
                            try {
                                hook(m).intercept(new XposedInterface.Hooker() {
                                    @Override public Object intercept(XposedInterface.Chain chain) throws Throwable {
                                        List<Object> args = chain.getArgs();
                                        Object[] na = args.toArray();
                                        boolean changed = false;
                                        for (int i = 0; i < na.length; i++) {
                                            if ((na[i] instanceof String || na[i] instanceof CharSequence) && match(na[i])) {
                                                log(4, "SpFix", "blocked Compose text " + label + ": " + na[i]);
                                                na[i] = "";
                                                changed = true;
                                            }
                                        }
                                        return changed ? chain.proceed(na) : chain.proceed();
                                    }
                                });
                                cnt++;
                            } catch (Throwable ignored) {}
                        }
                        log(4, "SpFix", "hooked Compose " + cn + " methods=" + cnt);
                    } catch (Throwable t) { try { log(4, "SpFix", "no Compose class " + cn); } catch (Throwable ignored) {} }
                }
            } catch (Throwable t) { try { log(6, "SpFix", "compose hook failed", t); } catch (Throwable ignored) {} }

            // Synchronous collapse: indicator must never draw a padded frame.
            try {
                Method m = View.class.getDeclaredMethod("onAttachedToWindow");
                hook(m).intercept(new XposedInterface.Hooker() {
                    @Override public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        View v = (View) chain.getThisObject();
                        if (isIndicator(v)) syncCollapse(v, "onAttachedToWindow-pre");
                        Object r = chain.proceed();
                        if (isIndicator(v)) syncCollapse(v, "onAttachedToWindow-post");
                        return r;
                    }
                });
                log(4, "SpFix", "hooked View.onAttachedToWindow");
            } catch (Throwable t) { try { log(6, "SpFix", "attach hook failed", t); } catch (Throwable ignored) {} }
            try {
                Method m = View.class.getDeclaredMethod("setVisibility", int.class);
                hook(m).intercept(new XposedInterface.Hooker() {
                    @Override public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        View v = (View) chain.getThisObject();
                        if (!Boolean.TRUE.equals(applying.get()) && isIndicator(v)) {
                            long t0 = System.nanoTime();
                            Object r = chain.proceed(new Object[]{View.GONE});
                            syncCollapse(v, "setVisibility");
                            try { log(4, "SpFix", "sync setVisibility intercepted dtUs=" + ((System.nanoTime()-t0)/1000)); } catch (Throwable ignored) {}
                            return r;
                        }
                        return chain.proceed();
                    }
                });
                log(4, "SpFix", "hooked View.setVisibility");
            } catch (Throwable t) { try { log(6, "SpFix", "visibility hook failed", t); } catch (Throwable ignored) {} }
            try {
                Method m = View.class.getDeclaredMethod("setLayoutParams", ViewGroup.LayoutParams.class);
                hook(m).intercept(new XposedInterface.Hooker() {
                    @Override public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        View v = (View) chain.getThisObject();
                        if (!Boolean.TRUE.equals(applying.get()) && isIndicator(v)) {
                            List<Object> args = chain.getArgs();
                            if (!args.isEmpty() && args.get(0) instanceof ViewGroup.LayoutParams) {
                                ViewGroup.LayoutParams lp = (ViewGroup.LayoutParams) args.get(0);
                                lp.height = 0;
                                if (lp instanceof ViewGroup.MarginLayoutParams) {
                                    ((ViewGroup.MarginLayoutParams) lp).topMargin = 0;
                                    ((ViewGroup.MarginLayoutParams) lp).bottomMargin = 0;
                                }
                            }
                            Object r = chain.proceed(args.toArray());
                            syncCollapse(v, "setLayoutParams");
                            return r;
                        }
                        return chain.proceed();
                    }
                });
                log(4, "SpFix", "hooked View.setLayoutParams");
            } catch (Throwable t) { try { log(6, "SpFix", "layoutparams hook failed", t); } catch (Throwable ignored) {} }
            log(4, "SpFix", "ready v1.10 sync-collapse");

        } catch (Throwable t) {
            try { log(6, "SpFix", "onPackageReady failed", t); } catch (Throwable ignored) {}
        }
    }
    private boolean containsMatch(View v) {
        if (v instanceof TextView && match(((TextView) v).getText())) return true;
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) if (containsMatch(vg.getChildAt(i))) return true;
        }
        return false;
    }
}
