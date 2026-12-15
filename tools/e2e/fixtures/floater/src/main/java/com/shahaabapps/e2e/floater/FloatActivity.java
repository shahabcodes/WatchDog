package com.shahaabapps.e2e.floater;

import android.app.Activity;
import android.app.PictureInPictureParams;
import android.os.Bundle;
import android.widget.TextView;

/** Full screen when opened; a floating player (picture-in-picture) once Home is pressed. */
public final class FloatActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        TextView text = new TextView(this);
        text.setText("Floater");
        setContentView(text);
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        enterPictureInPictureMode(new PictureInPictureParams.Builder().build());
    }
}
