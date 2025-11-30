package com.example.jjikmeok1;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.Gravity;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

public class image_analyze extends AppCompatActivity {

    private ImageView ivUserPhoto;
    private MaterialToolbar toolbar;
    private MaterialButton btnFindRecipe;
    private MaterialButton btnAddIngredient;
    private LinearLayout llIngredientList;

    private YOLOv5Detector detector;
    private ArrayList<String> detectedIngredientNames = new ArrayList<>();
    private Map<String, Float> ingredientConfidence = new HashMap<>();
    private HashSet<String> selectedIngredients = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_image_analyze);

        ivUserPhoto = findViewById(R.id.iv_user_photo);
        toolbar = findViewById(R.id.toolbar);
        btnFindRecipe = findViewById(R.id.btn_find_recipe);
        btnAddIngredient = findViewById(R.id.btn_add_ingredient);
        llIngredientList = findViewById(R.id.ll_ingredient_list);

        try {
            detector = new YOLOv5Detector(this);
        } catch (IOException e) {
            e.printStackTrace();
            Toast.makeText(this, "AI 모델 로드 실패", Toast.LENGTH_SHORT).show();
        }

        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> onBackPressed());

        loadImageFromIntent();

        // 레시피 찾기 버튼
        btnFindRecipe.setOnClickListener(v -> {
            if (selectedIngredients.isEmpty()) {
                Toast.makeText(this, "재료를 선택해주세요.", Toast.LENGTH_SHORT).show();
                return;
            }

            ArrayList<String> koreanIngredients = new ArrayList<>();
            for (String engName : selectedIngredients) {
                String korName = TranslationUtil.translate(engName);
                koreanIngredients.add(korName);
            }

            Toast.makeText(this, "재료(" + koreanIngredients + ")로 검색합니다.", Toast.LENGTH_SHORT).show();

            Intent intent = new Intent(image_analyze.this, RecipeListActivity.class);
            intent.putStringArrayListExtra("ingredients", koreanIngredients);
            startActivity(intent);
        });

        // 재료 추가 버튼
        btnAddIngredient.setOnClickListener(v -> showAddIngredientDialog());

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.image_analyze), (v, insets) -> {
            androidx.core.graphics.Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    // 재료 추가 다이얼로그
    private void showAddIngredientDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("재료 추가");

        final EditText input = new EditText(this);
        input.setHint("재료명을 입력하세요 (예: 두부)");
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setPadding(50, 40, 50, 40);
        builder.setView(input);

        builder.setPositiveButton("추가", (dialog, which) -> {
            String ingredient = input.getText().toString().trim();
            if (!ingredient.isEmpty()) {
                // 중복 체크
                for (String existing : detectedIngredientNames) {
                    String existingKorean = TranslationUtil.translate(existing);
                    if (existingKorean.equals(ingredient) || existing.equals(ingredient)) {
                        Toast.makeText(this, "이미 추가된 재료입니다.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                }

                detectedIngredientNames.add(ingredient);
                ingredientConfidence.put(ingredient, 100f); // 수동 추가는 100%
                selectedIngredients.add(ingredient);

                // UI 갱신
                addIngredientCard(ingredient, 100f, true);
                updateToolbarSubtitle();
                updateFindRecipeButton();

                Toast.makeText(this, ingredient + " 추가됨", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "재료명을 입력해주세요.", Toast.LENGTH_SHORT).show();
            }
        });

        builder.setNegativeButton("취소", (dialog, which) -> dialog.cancel());

        AlertDialog dialog = builder.create();
        dialog.show();
    }

    private void loadImageFromIntent() {
        boolean fromCamera = getIntent().getBooleanExtra("fromCamera", false);
        if (fromCamera) {
            Bundle extras = getIntent().getExtras();
            if (extras != null) {
                Bitmap bitmap = (Bitmap) extras.get("data");
                ivUserPhoto.setImageBitmap(bitmap);
                if (bitmap != null) analyzeImage(bitmap);
            }
        } else {
            String imageUriString = getIntent().getStringExtra("imageUri");
            if (imageUriString != null) {
                Uri imageUri = Uri.parse(imageUriString);
                try {
                    Bitmap bitmap = MediaStore.Images.Media.getBitmap(getContentResolver(), imageUri);
                    ivUserPhoto.setImageBitmap(bitmap);
                    analyzeImage(bitmap);
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    private void analyzeImage(Bitmap bitmap) {
        if (detector == null) return;

        List<YOLOv5Detector.Recognition> results = detector.detectObjects(bitmap);
        Bitmap mutableBitmap = bitmap.copy(Bitmap.Config.ARGB_8888, true);
        Canvas canvas = new Canvas(mutableBitmap);
        Paint paint = new Paint();
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(5);
        paint.setColor(Color.RED);
        paint.setTextSize(40);

        // 초기화
        detectedIngredientNames.clear();
        ingredientConfidence.clear();
        selectedIngredients.clear();
        llIngredientList.removeAllViews();

        // 중복 제거하며 가장 높은 신뢰도 저장
        Map<String, Float> bestConfidence = new HashMap<>();

        for (YOLOv5Detector.Recognition res : results) {
            canvas.drawRect(res.getLocation(), paint);
            canvas.drawText(res.getTitle(), res.getLocation().left, res.getLocation().top, paint);

            String name = res.getTitle();
            float conf = res.getConfidence() * 100;

            if (!bestConfidence.containsKey(name) || bestConfidence.get(name) < conf) {
                bestConfidence.put(name, conf);
            }
        }

        // UI에 카드 추가
        for (Map.Entry<String, Float> entry : bestConfidence.entrySet()) {
            String name = entry.getKey();
            float conf = entry.getValue();

            detectedIngredientNames.add(name);
            ingredientConfidence.put(name, conf);
            selectedIngredients.add(name); // 기본 선택

            addIngredientCard(name, conf, true);
        }

        ivUserPhoto.setImageBitmap(mutableBitmap);

        updateToolbarSubtitle();
        updateFindRecipeButton();

        if (detectedIngredientNames.isEmpty()) {
            Toast.makeText(this, "인식된 재료가 없습니다. 직접 추가해주세요.", Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, detectedIngredientNames.size() + "개 재료 인식됨", Toast.LENGTH_SHORT).show();
        }
    }

    // 재료 카드 동적 생성
    private void addIngredientCard(String ingredientName, float confidence, boolean isChecked) {
        // 한글 변환
        String koreanName = TranslationUtil.translate(ingredientName);

        // CardView 생성
        CardView cardView = new CardView(this);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        cardParams.setMargins(0, 0, 0, dpToPx(12));
        cardView.setLayoutParams(cardParams);
        cardView.setRadius(dpToPx(16));
        cardView.setCardElevation(dpToPx(2));
        cardView.setUseCompatPadding(true);

        // 내부 LinearLayout
        LinearLayout innerLayout = new LinearLayout(this);
        innerLayout.setOrientation(LinearLayout.HORIZONTAL);
        innerLayout.setPadding(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(16));
        innerLayout.setGravity(Gravity.CENTER_VERTICAL);

        // 체크박스
        CheckBox checkBox = new CheckBox(this);
        checkBox.setChecked(isChecked);
        checkBox.setOnCheckedChangeListener((buttonView, checked) -> {
            if (checked) {
                selectedIngredients.add(ingredientName);
            } else {
                selectedIngredients.remove(ingredientName);
            }
            updateToolbarSubtitle();
            updateFindRecipeButton();
        });

        // 텍스트 영역
        LinearLayout textLayout = new LinearLayout(this);
        textLayout.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        );
        textParams.setMargins(dpToPx(12), 0, 0, 0);
        textLayout.setLayoutParams(textParams);

        // 재료명
        TextView tvName = new TextView(this);
        tvName.setText(koreanName);
        tvName.setTextSize(18);
        tvName.setTextColor(Color.parseColor("#1C1C1E"));
        tvName.setTypeface(null, android.graphics.Typeface.BOLD);

        // 정확도
        TextView tvAccuracy = new TextView(this);
        tvAccuracy.setText("정확도 " + (int) confidence + "%");
        tvAccuracy.setTextSize(14);
        tvAccuracy.setTextColor(Color.parseColor("#8A8A8E"));

        textLayout.addView(tvName);
        textLayout.addView(tvAccuracy);

        // 삭제 버튼
        ImageView deleteBtn = new ImageView(this);
        deleteBtn.setImageResource(android.R.drawable.ic_menu_delete);
        deleteBtn.setColorFilter(Color.parseColor("#B0B0B0"));
        deleteBtn.setPadding(dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(8));
        deleteBtn.setOnClickListener(v -> {
            llIngredientList.removeView(cardView);
            detectedIngredientNames.remove(ingredientName);
            ingredientConfidence.remove(ingredientName);
            selectedIngredients.remove(ingredientName);
            updateToolbarSubtitle();
            updateFindRecipeButton();
            Toast.makeText(this, koreanName + " 삭제됨", Toast.LENGTH_SHORT).show();
        });

        // 조립
        innerLayout.addView(checkBox);
        innerLayout.addView(textLayout);
        innerLayout.addView(deleteBtn);
        cardView.addView(innerLayout);
        llIngredientList.addView(cardView);
    }

    private void updateToolbarSubtitle() {
        toolbar.setSubtitle(selectedIngredients.size() + "개 재료 선택됨");
    }

    private void updateFindRecipeButton() {
        btnFindRecipe.setText("레시피 찾기 (" + selectedIngredients.size() + "개 재료)");
    }

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (detector != null) detector.close();
    }
}