package com.whitecloud233.modid.omniparticles.render.bedrock;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import net.neoforged.fml.ModList;

/** Read the optional Iris API (also used by Oculus), without a linkage or runtime dependency in the published mod. */
final class OculusPack {
    private static Access access=load();

    private OculusPack() {}

    private static Access load() {
        if(!ModList.get().isLoaded("iris")&&!ModList.get().isLoaded("oculus"))return null;
        try {
            var type=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            return new Access(type.getMethod("getInstance").invoke(null), type.getMethod("isShaderPackInUse"),
                    type.getMethod("isRenderingShadowPass"));
        } catch(ReflectiveOperationException|LinkageError|SecurityException e) {
            log(e);
            return null;
        }
    }

    static boolean enabled() {
        var a=access;
        return a!=null && a.query(a.active,false);
    }

    static boolean activeShadowPass() {
        var a=access;
        return a!=null && a.query(a.active,false) && a.query(a.shadow,false);
    }

    static boolean shadowPass() {
        var a=access;
        // Fail closed once a compat frame is already open; never paint the main target from an unclassified pass.
        return a==null || a.query(a.shadow,true);
    }

    private static void log(Throwable error) {
        LogUtils.getLogger().warn("Cannot query Iris/Oculus shader status; skill FX will use its normal NeoForge path",error);
    }

    private record Access(Object instance,Method active,Method shadow) {
        boolean query(Method method,boolean fallback) {
            try {
                return Boolean.TRUE.equals(method.invoke(instance));
            } catch(ReflectiveOperationException|LinkageError|RuntimeException e) {
                access=null;
                log(e);
                return fallback;
            }
        }
    }
}
