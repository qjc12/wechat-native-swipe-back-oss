package io.jieh.wechatback;

import android.app.Activity;
import android.os.Bundle;
import android.widget.ScrollView;
import android.widget.TextView;

public final class GuideActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView page = new ScrollView(this);
        TextView directions = new TextView(this);
        directions.setTextSize(16);
        directions.setLineSpacing(0, 1.16f);
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        directions.setPadding(pad, pad * 2, pad, pad);
        directions.setText("微信右滑返回 · 0.1.16\n\n"
                + "在 LSPosed 中启用本模块，作用域只选「微信」。强行停止微信后重新打开。\n\n"
                + "在公众号文章页，可以尝试页面中间或右半边起手向右滑。这版保留上一版最左侧中段让行。\n\n"
                + "此版本用系统接口给微信原有手势让行，不截图、不绘制上一页，也不模拟返回键。系统是否实际让行以手机效果为准。\n\n"
                + "不生效时可在 LSPosed 日志中只搜索「微信右滑返回」。");
        page.addView(directions);
        setContentView(page);
    }
}
