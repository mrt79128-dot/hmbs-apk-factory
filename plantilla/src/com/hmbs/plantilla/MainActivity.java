package com.hmbs.plantilla;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.TextView;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String texto = getString(R.string.descripcion);
        String jid = getString(R.string.jid);
        if (jid != null && jid.trim().length() > 0) {
            texto = texto + "\n\n" + jid;
        }

        TextView vista = new TextView(this);
        vista.setText(texto);
        vista.setTextSize(24);
        vista.setGravity(Gravity.CENTER);
        int padding = (int) (24 * getResources().getDisplayMetrics().density);
        vista.setPadding(padding, padding, padding, padding);
        setContentView(vista);
    }
}
