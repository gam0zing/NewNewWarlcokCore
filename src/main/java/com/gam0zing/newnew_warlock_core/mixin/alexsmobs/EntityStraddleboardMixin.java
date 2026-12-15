package com.gam0zing.newnew_warlock_core.mixin.alexsmobs;

import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;

/**
 * 修复 Alex's Mobs 26.3 移植版跨板（EntityStraddleboard）完全没有移动能力的问题。
 * <p>原实现依赖两处已被 26.3 改掉的旧 API：</p>
 * <ol>
 *   <li>{@code Entity#isControlledByLocalInstance()} 已被 {@code isLocalInstanceAuthoritative()} /
 *       {@code isClientAuthoritative()} / {@code isLocalClientAuthoritative()} 取代，跨板里返回 false 的覆写
 *       因此变成死方法。默认推导下骑手是玩家，于是跨板变成“客户端权威”：客户端每个 tick 都会把从未被模拟的
 *       原地位置通过 {@code ServerboundMoveVehiclePacket} 上报，服务端 {@code handleMoveVehicle} 再照单全收，
 *       位置被反复回写；而跨板自身只会在服务端分支跑物理。</li>
 *   <li>服务端分支的推力来自 {@code rider.zza}。26.3 里 {@code zza} 只有 {@code LocalPlayer}（纯客户端）会写入，
 *       服务端的 {@code ServerPlayer.zza} 永远为 0，推力恒为 0。</li>
 * </ol>
 * <p>这里把权威性改回“仅服务端权威”，并在服务端改用 {@link ServerPlayer#getLastClientInput()} 读取真实按键。</p>
 */
@Mixin(targets = "com.github.alexthe668.alexsmobs.entity.EntityStraddleboard", remap = false)
public abstract class EntityStraddleboardMixin {

    /**
     * 服务端权威：服务端 {@code isLocalInstanceAuthoritative()} = {@code !isClientAuthoritative()} 变为 true，
     * 跨板的 {@code move(MoverType.SELF, ...)} 才会被允许执行。
     */
    public boolean isClientAuthoritative() {
        return false;
    }

    /**
     * 客户端非权威：客户端不再认为自己该模拟跨板，从而停止发送 {@code ServerboundMoveVehiclePacket}，
     * 位置完全由服务端下发。
     */
    protected boolean isLocalClientAuthoritative() {
        return false;
    }

    /**
     * 把旧代码里的 {@code player.zza} 换成服务端能拿到的 {@code Input} 按键状态。
     * <p>调用点原本会做 {@code max(0, zza)}，因此这里只需要给出 0/1 的前进量。</p>
     */
    @Redirect(
            method = "tick",
            at = @At(
                    value = "FIELD",
                    opcode = Opcodes.GETFIELD,
                    target = "Lnet/minecraft/world/entity/player/Player;zza:F"))
    private static float warlock$riderForwardInput(Player rider) {
        if (rider instanceof ServerPlayer serverPlayer) {
            Input input = serverPlayer.getLastClientInput();
            return input.forward() && !input.backward() ? 1.0F : 0.0F;
        }
        return rider.zza;
    }
}
