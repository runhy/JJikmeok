package com.example.jjikmeok1;

import java.util.ArrayList;
import java.util.List;

public class ChatModel {
    public String model = "gpt-3.5-turbo"; // 사용할 모델
    public List<Message> messages = new ArrayList<>();

    public ChatModel(String userMessage) {
        // AI에게 역할을 부여 (가스라이팅)
        this.messages.add(new Message("system", "너는 요리 초보를 도와주는 친절한 셰프야. 한국어로 3줄 이내로 짧게 대답해줘."));
        // 사용자의 질문
        this.messages.add(new Message("user", userMessage));
    }

    public static class Message {
        public String role;
        public String content;

        public Message(String role, String content) {
            this.role = role;
            this.content = content;
        }
    }

    // 응답 받을 때 쓰는 구조
    public static class Response {
        public List<Choice> choices;
        public static class Choice {
            public Message message;
        }
    }
}