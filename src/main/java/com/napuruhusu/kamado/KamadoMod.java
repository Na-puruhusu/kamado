package com.napuruhusu.kamado;

import com.napuruhusu.kamado.network.KamadoNetwork;
import net.minecraftforge.fml.common.Mod;

@Mod(KamadoMod.MOD_ID)
public final class KamadoMod {
    public static final String MOD_ID = "kamado";

    public KamadoMod() {
        KamadoNetwork.register();
    }
}
