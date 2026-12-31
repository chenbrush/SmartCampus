package com.chenbrush.smartcampus;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.chenbrush.smartcampus.adapter.SegmentedListAdapter;

import java.util.Arrays;

public class ServiceListsActivity extends AppCompatActivity {

    private final SegmentedListAdapter adapter = new SegmentedListAdapter();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_service_lists);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        findViewById(R.id.tool_bar).setOnClickListener(view -> finish());

        RecyclerView rvList = findViewById(R.id.rv_list);
        rvList.setAdapter(adapter);
        setDefaultItems();
    }

    private void setDefaultItems() {
        if (adapter.getItemCount() != 0) {
            return;
        }

        adapter.submitItems(Arrays.asList(
            new SegmentedListAdapter.Item(
                0,
                "学生证补办",
                null,
                R.drawable.book_5_24px,
                0
            ),
            new SegmentedListAdapter.Item(
                1,
                "热水卡充值",
                null,
                R.drawable.credit_card_24px,
                0
            )
        ));
    }
}
