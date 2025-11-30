package com.example.jjikmeok1;

import java.util.HashMap;
import java.util.Map;

public class TranslationUtil {
    private static final Map<String, String> map = new HashMap<>();

    static {
        // [YOLO 라벨 (소문자 기준)] -> [만개의레시피 검색어 (한글)]

        // 1. 과일 & 채소
        map.put("abocado", "아보카도");       // 오타 그대로 반영
        map.put("apple", "사과");
        map.put("brocolli", "브로콜리");      // 오타 그대로 반영
        map.put("cabbage", "양배추");
        map.put("carrot", "당근");
        map.put("cheongyang red pepper", "청양고추");
        map.put("chives", "부추");
        map.put("cucumber", "오이");
        map.put("daikon", "무");
        map.put("eggplant", "가지");
        map.put("enoki", "팽이버섯");
        map.put("freshbananas", "바나나");    // 특이한 이름 반영
        map.put("garlic", "마늘");
        map.put("large green onion", "대파");
        map.put("lemon", "레몬");
        map.put("lettuce", "상추");
        map.put("onion", "양파");
        map.put("orange", "오렌지");
        map.put("oriental melon", "참외");
        map.put("paprika", "파프리카");
        map.put("potato", "감자");
        map.put("tomato", "토마토");
        map.put("bean sprouts", "콩나물");

        // 2. 단백질 & 기타
        map.put("egg", "달걀");

        // (참고) 이번 리스트에는 없지만 혹시 몰라 남겨두는 것들
        map.put("beef", "소고기");
        map.put("pork", "돼지고기");
        map.put("chicken", "닭고기");
        map.put("kimchi", "김치");
        map.put("spam", "스팸");
        map.put("corn", "옥수수");
    }

    public static String translate(String englishName) {
        if (englishName == null) return "";

        // 대소문자 섞여있을 수 있으니 소문자로 통일해서 검색
        String key = englishName.toLowerCase().trim();

        if (map.containsKey(key)) {
            return map.get(key);
        }
        return englishName; // 번역 못하면 영어 그대로 반환
    }
}