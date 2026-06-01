package com.example.ragdemo.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class HashingEmbeddingService {
    private static final int DIMENSIONS = 384;
    private static final Pattern TOKEN_PATTERN = Pattern.compile("\\p{IsHan}|[\\p{L}\\p{N}_]+");

    public double[] embed(String text) {
        double[] vector = new double[DIMENSIONS];
        for (String token : tokens(text)) {
            addToken(vector, token, 1.0);
        }
        normalize(vector);
        return vector;
    }

    public String serialize(double[] vector) {
        StringBuilder builder = new StringBuilder(vector.length * 8);
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(vector[i]);
        }
        return builder.toString();
    }

    public double[] deserialize(String value) {
        double[] vector = new double[DIMENSIONS];
        if (value == null || value.isBlank()) {
            return vector;
        }
        String[] parts = value.split(",");
        int length = Math.min(parts.length, DIMENSIONS);
        for (int i = 0; i < length; i++) {
            vector[i] = Double.parseDouble(parts[i]);
        }
        return vector;
    }

    public double cosine(double[] left, double[] right) {
        double score = 0;
        int length = Math.min(left.length, right.length);
        for (int i = 0; i < length; i++) {
            score += left[i] * right[i];
        }
        return score;
    }

    private List<String> tokens(String text) {
        String normalized = text == null ? "" : text.toLowerCase(Locale.ROOT);
        List<String> tokens = new ArrayList<>();
        Matcher matcher = TOKEN_PATTERN.matcher(normalized);
        while (matcher.find()) {
            String token = matcher.group();
            tokens.add(token);
            if (token.length() > 2 && token.codePoints().allMatch(codePoint -> Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN)) {
                addCharacterNgrams(tokens, token);
            }
        }
        return tokens;
    }

    private void addCharacterNgrams(List<String> tokens, String token) {
        int[] codePoints = token.codePoints().toArray();
        for (int i = 0; i + 1 < codePoints.length; i++) {
            tokens.add(new String(codePoints, i, 2));
        }
    }

    private void addToken(double[] vector, String token, double weight) {
        int hash = token.hashCode();
        int bucket = Math.floorMod(hash, DIMENSIONS);
        double sign = (hash & 1) == 0 ? 1.0 : -1.0;
        vector[bucket] += sign * weight;
    }

    private void normalize(double[] vector) {
        double sum = 0;
        for (double value : vector) {
            sum += value * value;
        }
        if (sum == 0) {
            return;
        }
        double norm = Math.sqrt(sum);
        for (int i = 0; i < vector.length; i++) {
            vector[i] = vector[i] / norm;
        }
    }
}
