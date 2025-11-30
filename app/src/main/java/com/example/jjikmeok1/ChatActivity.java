package com.example.jjikmeok1;

import android.os.Bundle;
import android.text.method.ScrollingMovementMethod;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChatActivity extends AppCompatActivity {

    private TextView tvChatLog;
    private EditText etMessage;
    private Button btnSend;
    private OpenAiService aiService;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        tvChatLog = findViewById(R.id.tv_chat_log);
        tvChatLog.setMovementMethod(new ScrollingMovementMethod()); // 스크롤 가능하게

        etMessage = findViewById(R.id.et_message);
        btnSend = findViewById(R.id.btn_send);

        // Retrofit 설정 (OpenAI 주소)
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl("https://api.openai.com/")
                .addConverterFactory(GsonConverterFactory.create())
                .build();
        aiService = retrofit.create(OpenAiService.class);

        btnSend.setOnClickListener(v -> {
            String question = etMessage.getText().toString();
            if (question.isEmpty()) return;

            // 내 질문 표시
            tvChatLog.append("\n\n🧑‍🍳 나: " + question);
            tvChatLog.append("\n(답변 생각 중...)");
            etMessage.setText("");

            // AI에게 전송
            askGPT(question);
        });
    }

    private void askGPT(String question) {
        ChatModel request = new ChatModel(question);

        aiService.sendMessage(request).enqueue(new Callback<ChatModel.Response>() {
            @Override
            public void onResponse(Call<ChatModel.Response> call, Response<ChatModel.Response> response) {
                if (response.isSuccessful() && response.body() != null) {
                    // AI 답변 표시
                    String answer = response.body().choices.get(0).message.content;
                    tvChatLog.append("\n🤖 셰프: " + answer);
                } else {
                    // API 키가 없으면 여기가 실행됨
                    tvChatLog.append("\n⚠️ 오류: API 키가 없거나 틀렸습니다.");
                }
            }

            @Override
            public void onFailure(Call<ChatModel.Response> call, Throwable t) {
                tvChatLog.append("\n⚠️ 통신 실패: 인터넷 연결을 확인하세요.");
            }
        });
    }
}