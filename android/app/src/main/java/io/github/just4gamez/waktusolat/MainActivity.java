package io.github.just4gamez.waktusolat;

import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Plugin sendiri: saluran azan melalui bunyi penggera (lepas mod senyap)
        registerPlugin(AzanSaluranPlugin.class);
        // Azan dimainkan oleh apps sendiri (kuat bunyi boleh dipilih) dan kemas kini dari GitHub
        registerPlugin(AzanPenggeraPlugin.class);
        registerPlugin(KemasKiniPlugin.class);
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
    }
}
