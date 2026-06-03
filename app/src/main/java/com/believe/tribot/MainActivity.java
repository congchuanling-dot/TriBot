package com.believe.tribot;

import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        // 找到按钮和文字控件
        Button btnHello = findViewById(R.id.btn_hello);
        TextView tvResult = findViewById(R.id.tv_result);

        // 点击按钮 → 显示 Hello World
        btnHello.setOnClickListener(v -> {
            tvResult.setText("Hello World");
        });
    }
}
