# Keep Room entities, DAOs, and Database
-keep class com.scrollbuddy.app.data.** { *; }

# Keep custom XML-inflated views
-keep public class com.scrollbuddy.app.ui.CuteBotView {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}
-keep public class com.scrollbuddy.app.ui.WeeklyBarChartView {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}

# Keep Services and AppWidgetProvider
-keep class com.scrollbuddy.app.service.** { *; }
-keep class com.scrollbuddy.app.widget.** { *; }
