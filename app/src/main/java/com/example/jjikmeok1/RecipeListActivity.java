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
    private ChipGroup chipGroupSort;
    private Chip chipSortRecommended;
    private Chip chipSortAccuracy;
    private Chip chipSortViewCount;  // 조회수순 토글
    private RecyclerView recyclerView;
    private ProgressBar progressBar;
    private TextView tvResultCount;

    private RecipeAdapter adapter;
    private List<RecipeCrawler.Recipe> recipeList = new ArrayList<>();
    private ArrayList<String> ingredients;

    private RecipeCrawler recipeCrawler;
    private int currentSortOption = RecipeCrawler.SORT_RECOMMENDED;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recipe_list);

        toolbar = findViewById(R.id.toolbar);
        chipGroupIngredients = findViewById(R.id.chip_group_ingredients);
        chipGroupSort = findViewById(R.id.chip_group_sort);
        chipSortRecommended = findViewById(R.id.chip_sort_recommended);
        chipSortAccuracy = findViewById(R.id.chip_sort_accuracy);
        chipSortViewCount = findViewById(R.id.chip_sort_view_count);
        recyclerView = findViewById(R.id.recycler_view_recipes);
        progressBar = findViewById(R.id.progress_bar);
        tvResultCount = findViewById(R.id.tv_result_count);

        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("추천 레시피");
        }
        toolbar.setNavigationOnClickListener(v -> onBackPressed());

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RecipeAdapter(recipeList);
        recyclerView.setAdapter(adapter);

        recipeCrawler = new RecipeCrawler();

        ingredients = getIntent().getStringArrayListExtra("ingredients");

        // 정렬 옵션 클릭 리스너
        setupSortChips();

        if (ingredients != null && !ingredients.isEmpty()) {
            setupIngredientChips(ingredients);
            searchRecipes(ingredients, currentSortOption);
        } else {
            Toast.makeText(this, "재료가 없습니다.", Toast.LENGTH_SHORT).show();
            progressBar.setVisibility(View.GONE);
        }
    }

    private boolean viewCountSortEnabled = false;

    private void setupSortChips() {
        // 추천순 클릭
        chipSortRecommended.setOnClickListener(v -> {
            if (currentSortOption != RecipeCrawler.SORT_RECOMMENDED) {
                currentSortOption = RecipeCrawler.SORT_RECOMMENDED;
                chipSortRecommended.setChecked(true);
                chipSortAccuracy.setChecked(false);

                if (ingredients != null && !ingredients.isEmpty()) {
                    searchRecipes(ingredients, currentSortOption);
                }
            }
        });

        // 정확순 클릭
        chipSortAccuracy.setOnClickListener(v -> {
            if (currentSortOption != RecipeCrawler.SORT_ACCURACY) {
                currentSortOption = RecipeCrawler.SORT_ACCURACY;
                chipSortRecommended.setChecked(false);
                chipSortAccuracy.setChecked(true);

                if (ingredients != null && !ingredients.isEmpty()) {
                    searchRecipes(ingredients, currentSortOption);
                }
            }
        });

        // 조회수순 토글 (추가 정렬)
        chipSortViewCount.setOnClickListener(v -> {
            viewCountSortEnabled = !viewCountSortEnabled;
            chipSortViewCount.setChecked(viewCountSortEnabled);
            recipeCrawler.setSortByViewCount(viewCountSortEnabled);

            if (ingredients != null && !ingredients.isEmpty()) {
                searchRecipes(ingredients, currentSortOption);
            }
        });

        // 기본 선택
        chipSortRecommended.setChecked(true);
        chipSortViewCount.setChecked(false);
    }

    private void setupIngredientChips(ArrayList<String> ingredients) {
        chipGroupIngredients.removeAllViews();
        for (String ing : ingredients) {
            Chip chip = new Chip(this);
            chip.setText(ing);
            chip.setChipBackgroundColorResource(R.color.chip_background);
            chip.setTextColor(getResources().getColor(R.color.chip_text, null));
            chipGroupIngredients.addView(chip);
        }
    }

    private void searchRecipes(List<String> ingredientList, int sortOption) {
        progressBar.setVisibility(View.VISIBLE);
        recyclerView.setVisibility(View.GONE);
        tvResultCount.setText("레시피를 찾는 중...");

        recipeCrawler.searchByIngredients(ingredientList, sortOption, new RecipeCrawler.RecipeSearchCallback() {
            @Override
            public void onSuccess(List<RecipeCrawler.Recipe> recipes) {
                progressBar.setVisibility(View.GONE);

                if (recipes != null && !recipes.isEmpty()) {
                    recipeList.clear();
                    recipeList.addAll(recipes);
                    adapter.notifyDataSetChanged();

                    recyclerView.setVisibility(View.VISIBLE);

                    String sortText = (sortOption == RecipeCrawler.SORT_RECOMMENDED) ? "추천순" : "정확순";
                    if (viewCountSortEnabled) {
                        sortText += " + 조회수순";
                    }
                    tvResultCount.setText("총 " + recipes.size() + "개의 레시피 (" + sortText + ")");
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

    // 어댑터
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

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (recipeCrawler != null) {
            recipeCrawler.shutdown();
        }
    }
}