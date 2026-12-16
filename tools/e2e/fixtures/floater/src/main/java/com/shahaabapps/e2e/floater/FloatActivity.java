package com.shahaabapps.e2e.floater;

import android.app.Activity;
import android.app.PictureInPictureParams;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.File;

/**
 * Full screen when opened; a floating player (picture-in-picture) once Home is pressed.
 * Shows files/picture.jpg full screen when a test put one there (run-as), for "Check pictures".
 */
public final class FloatActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        File picture = new File(getFilesDir(), "picture.jpg");
        if (picture.exists()) {
            ImageView image = new ImageView(this);
            image.setBackgroundColor(Color.WHITE);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setImageBitmap(BitmapFactory.decodeFile(picture.getPath()));
            setContentView(image);
            return;
        }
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
