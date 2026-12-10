package net.focusfixture.timer;
import android.app.Activity;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class FixtureActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(30, 90, 30, 30);
        TextView title = new TextView(this);
        title.setText("App Limit Fixture");
        title.setTextSize(28);
        root.addView(title);
        setContentView(root);
    }
}
