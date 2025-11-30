package com.example.jjikmeok1;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.Headers;
import retrofit2.http.POST;

public interface OpenAiService {
    @Headers({
            "Content-Type: application/json",
            // ★ 중요: sk- 로 시작하는 키를 아래에 넣어야 합니다! (없으면 에러남)
            "Authorization: Bearer sk-여기에_API키를_넣으세요"
    })
    @POST("v1/chat/completions")
    Call<ChatModel.Response> sendMessage(@Body ChatModel request);
}