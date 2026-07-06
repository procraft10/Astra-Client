package com.astraclient.mixin;

import com.astraclient.client.RadioService;
import com.astraclient.client.SeekableAudioStream;
import net.minecraft.client.sound.AudioStream;
import net.minecraft.client.sound.Source;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Source.class)
public abstract class SourceMixin {
    @Shadow private int pointer;

    @Inject(method = "play", at = @At("HEAD"))
    private void onPlay(CallbackInfo ci) {
        RadioService.getInstance().onSourceCreated(pointer, (Source)(Object) this);
    }

    @ModifyVariable(method = "setStream", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    private AudioStream onSetStream(AudioStream stream) {
        if (stream != null && !(stream instanceof SeekableAudioStream)) {
            SeekableAudioStream seekable = new SeekableAudioStream(stream);
            RadioService.getInstance().onStreamAttached(seekable);
            return seekable;
        }
        return stream;
    }
}
