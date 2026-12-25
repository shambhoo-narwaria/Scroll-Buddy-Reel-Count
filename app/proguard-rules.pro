# Keep Room entities, DAOs, and Database
-keep class com.scrollbuddy.app.data.** { *; }

# Keep all custom XML-inflated views
-keep public class com.scrollbuddy.app.ui.** extends android.view.View {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}

# Keep Services and AppWidgetProvider
-keep class com.scrollbuddy.app.service.** { *; }
-keep class com.scrollbuddy.app.widget.** { *; }
