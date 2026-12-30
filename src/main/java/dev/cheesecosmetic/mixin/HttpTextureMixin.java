package dev.cheesecosmetic.mixin;

import dev.cheesecosmetic.net.RobustHttpURLConnection;
import java.net.Proxy;
import java.net.URL;
import java.net.URLConnection;
import net.minecraft.client.renderer.texture.HttpTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Route vanilla skin/cape downloads through the mod's proxy-aware HTTP client. */
@Mixin(HttpTexture.class)
public abstract class HttpTextureMixin {
    @Redirect(
        method = "lambda$load$4",
        at = @At(
            value = "INVOKE",
            target = "Ljava/net/URL;openConnection(Ljava/net/Proxy;)Ljava/net/URLConnection;"
        )
    )
    private URLConnection cheesecosmetic$openConnection(URL url, Proxy proxy) {
        return new RobustHttpURLConnection(url);
    }
}
