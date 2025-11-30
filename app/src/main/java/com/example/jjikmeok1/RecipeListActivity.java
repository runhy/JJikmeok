package com.example.jjikmeok1;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.List;

public class RecipeListActivity extends AppCompatActivity {

    private MaterialToolbar toolbar;
    private ChipGroup chipGroupIngredients;
    private RecyclerView recyclerView;
    private ProgressBar progressBar;
    private TextView tvResultCount;

    private RecipeAdapter adapter;
    private List<RecipeCrawler.Recipe> recipeList = new ArrayList<>();
    private ArrayList<String> ingredients;

    private RecipeCrawler recipeCrawler; // 크롤러

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recipe_list);

        toolbar = findViewById(R.id.toolbar);
        chipGroupIngredients = findViewById(R.id.chip_group_ingredients);
        recyclerView = findViewById(R.id.recycler_view_recipes);
        progressBar = findViewById(R.id.progress_bar);
        tvResultCount = findViewById(R.id.tv_result_count);

        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("추천 결과");
        }
        toolbar.setNavigationOnClickListener(v -> onBackPressed());

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RecipeAdapter(recipeList);
        recyclerView.setAdapter(adapter);

        // 크롤러 생성
        recipeCrawler = new RecipeCrawler();

        ingredients = getIntent().getStringArrayListExtra("ingredients");

        if (ingredients != null && !ingredients.isEmpty()) {
            setupChips(ingredients);
            // 크롤링 시작!
            searchRecipes(ingredients);
        } else {
            Toast.makeText(this, "재료가 없습니다.", Toast.LENGTH_SHORT).show();
            progressBar.setVisibility(View.GONE);
        }
    }

    private void setupChips(ArrayList<String> ingredients) {
        chipGroupIngredients.removeAllViews();
        for (String ing : ingredients) {
            Chip chip = new Chip(this);
            chip.setText(ing);
            chipGroupIngredients.addView(chip);
        }
    }

    private void searchRecipes(List<String> ingredientList) {
        // 팀원의 크롤러 사용
        recipeCrawler.searchByIngredients(ingredientList, new RecipeCrawler.RecipeSearchCallback() {
            @Override
            public void onSuccess(List<RecipeCrawler.Recipe> recipes) {
                progressBar.setVisibility(View.GONE);

                if (recipes != null && !recipes.isEmpty()) {
                    recipeList.clear();
                    recipeList.addAll(recipes);
                    adapter.notifyDataSetChanged();

                    recyclerView.setVisibility(View.VISIBLE);
                    tvResultCount.setText("총 " + recipes.size() + "개의 레시피를 찾았습니다.");
                } else {
                    tvResultCount.setText("검색 결과가 없습니다.");
                }
            }

            @Override
            public void onError(String errorMessage) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(RecipeListActivity.this, "오류: " + errorMessage, Toast.LENGTH_SHORT).show();
            }
        });
    }

    // 어댑터 (크롤러 데이터 연결)
    class RecipeAdapter extends RecyclerView.Adapter<RecipeAdapter.ViewHolder> {
        private List<RecipeCrawler.Recipe> mList;

        public RecipeAdapter(List<RecipeCrawler.Recipe> list) {
            this.mList = list;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_recipe, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            RecipeCrawler.Recipe recipe = mList.get(position);

            holder.tvTitle.setText(recipe.getTitle());
            holder.tvAuthor.setText(recipe.getAuthor());
            holder.tvViewCount.setText(recipe.getViewCount());

            if (recipe.getImageUrl() != null && !recipe.getImageUrl().isEmpty()) {
                Glide.with(holder.itemView.getContext())
                        .load(recipe.getImageUrl())
                        .into(holder.ivImage);
            }

            // 클릭 시 브라우저로 이동
            holder.itemView.setOnClickListener(v -> {
                Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(recipe.getUrl()));
                startActivity(browserIntent);
            });
        }

        @Override
        public int getItemCount() {
            return mList.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvTitle, tvAuthor, tvViewCount;
            ImageView ivImage;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvTitle = itemView.findViewById(R.id.tv_recipe_title);
                tvAuthor = itemView.findViewById(R.id.tv_recipe_author);
                tvViewCount = itemView.findViewById(R.id.tv_recipe_view_count);
                ivImage = itemView.findViewById(R.id.iv_recipe_image);
            }
        }
    }
}