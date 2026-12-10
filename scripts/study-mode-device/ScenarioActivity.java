package com.google.android.youtube;
import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.ViewGroup;

public class ScenarioActivity extends Activity {
    @Override public void onCreate(Bundle b) { super.onCreate(b); display(getIntent()); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); display(i); }
    private void display(Intent i) {
        String screen = i.getStringExtra("screen");
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        body.setPadding(30,100,30,30);
        switch (screen == null ? "home" : screen) {
            case "shorts":
                body.setId(id("reel_player_view")); label(body, "Fixture Vertical Short", "headline_title");
                break;
            case "approved":
            case "unapproved":
                boolean approved = screen.equals("approved");
                body.setId(id("watch_panel"));
                label(body, "Video player", "watch_player");
                label(body, approved ? "Fixture Algebra Lecture" : "Fixture Entertainment Clip", "watch_title_text");
                label(body, approved ? "Fixture Study Academy" : "Fixture Entertainment", "channel_name");
                label(body, "Subscribe", "subscribe_button");
                break;
            default:
                body.setId(id("home_feed"));
                label(body, "Fixture Home Feed", "headline_title");
        }
        setContentView(body);
    }
    private int id(String name) { return getResources().getIdentifier(name,"id",getPackageName()); }
    private void label(LinearLayout body, String text, String id) {
        TextView node = new TextView(this);
        node.setText(text); node.setId(id(id)); node.setTextSize(22);
        node.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        body.addView(node, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 72));
    }
}
