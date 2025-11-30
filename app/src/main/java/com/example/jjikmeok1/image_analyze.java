package com.example.jjikmeok1;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class image_analyze extends AppCompatActivity {

    private ImageView ivUserPhoto;
    private MaterialToolbar toolbar;
    private MaterialButton btnFindRecipe;
    private MaterialButton btnAddIngredient;

    private YOLOv5Detector detector;
    private ArrayList<String> detectedIngredientNames = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_image_analyze);

        ivUserPhoto = findViewById(R.id.iv_user_photo);
        toolbar = findViewById(R.id.toolbar);
        btnFindRecipe = findViewById(R.id.btn_find_recipe);
        btnAddIngredient = findViewById(R.id.btn_add_ingredient);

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

        // 버튼 클릭 이벤트
        btnFindRecipe.setOnClickListener(v -> {
            // ★ 여기가 중요! 리스트가 비어있으면 안 넘어감
            if (detectedIngredientNames.isEmpty()) {
                Toast.makeText(this, "먼저 재료를 분석해주세요.", Toast.LENGTH_SHORT).show();
                return;
            }

            // 번역 및 이동
            ArrayList<String> koreanIngredients = new ArrayList<>();
            for (String engName : detectedIngredientNames) {
                String korName = TranslationUtil.translate(engName);
                koreanIngredients.add(korName);
            }

            // 중복 제거 코드
            // 리스트를 HashSet(집합)으로 변환했다가 다시 리스트로 만들면 중복이 사라집니다.
            ArrayList<String> uniqueIngredients = new ArrayList<>(new java.util.HashSet<>(koreanIngredients));

            // 안내 메시지 (중복 제거된 목록 확인)
            Toast.makeText(this, "재료(" + uniqueIngredients + ")로 검색합니다.", Toast.LENGTH_SHORT).show();

            Intent intent = new Intent(image_analyze.this, RecipeListActivity.class);
            // 🔥 [수정 포인트] 중복 제거된 리스트(uniqueIngredients)를 넘깁니다.
            intent.putStringArrayListExtra("ingredients", uniqueIngredients);
            startActivity(intent);
        });

        btnAddIngredient.setOnClickListener(v -> {
            Toast.makeText(this, "재료 추가 기능", Toast.LENGTH_SHORT).show();
        });

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.image_analyze), (v, insets) -> {
            androidx.core.graphics.Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    private void loadImageFromIntent() {
        boolean fromCamera = getIntent().getBooleanExtra("fromCamera", false);
        if (fromCamera) {
            Bundle extras = getIntent().getExtras();
            if(extras != null) {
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

    // ★★★ 여기가 바로 analyzeImage 함수입니다! ★★★
    // (파일의 맨 아래쪽에 있습니다)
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

        // ★ [핵심] 리스트 초기화하고 이름 담기
        detectedIngredientNames.clear();

        for (YOLOv5Detector.Recognition res : results) {
            canvas.drawRect(res.getLocation(), paint);
            canvas.drawText(res.getTitle(), res.getLocation().left, res.getLocation().top, paint);

            // ★ 이 줄이 있어야 버튼이 눌립니다!
            detectedIngredientNames.add(res.getTitle());
        }

        ivUserPhoto.setImageBitmap(mutableBitmap);
        Toast.makeText(this, "발견: " + detectedIngredientNames.toString(), Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (detector != null) detector.close();
    }
}