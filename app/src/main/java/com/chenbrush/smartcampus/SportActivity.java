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

public class SportActivity extends AppCompatActivity {

    private SegmentedListAdapter adapter = new SegmentedListAdapter();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_sport);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        findViewById(R.id.tool_bar).setOnClickListener(view -> finish());
        RecyclerView recyclerView = findViewById(R.id.rv_list);
        recyclerView.setAdapter(adapter);
        addDefaultItem();

    }

    private void addDefaultItem(){
        if (adapter.getItemCount() != 0) return;

        adapter.submitItems(Arrays.asList(
            new SegmentedListAdapter.Item(
                0,
                "编辑目标步数",
                null,
                R.drawable.edit_24px,
                0
            ),
            new SegmentedListAdapter.Item(
                1,
                "编辑今日步数",
                null,
                R.drawable.contract_edit_24px,
                0
            ),
            new SegmentedListAdapter.Item(
                2,
                "查看排行榜",
                null,
                R.drawable.format_list_numbered_24px,
                0
            )

        ));
    }
}
