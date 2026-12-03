package com.affirm.android.model;

import android.os.Parcel;

import java.util.List;
import java.util.Map;

import androidx.annotation.Nullable;

final class MetadataUtils {

    private MetadataUtils() {
    }

    // Other types either crash when the checkout is parceled for the checkout screen, or are
    // sent as unexpected JSON by Gson.
    static void requireSupported(String path, @Nullable Object value) {
        if ((value instanceof Double
                && (((Double) value).isNaN() || ((Double) value).isInfinite()))
                || (value instanceof Float
                && (((Float) value).isNaN() || ((Float) value).isInfinite()))) {
            throw new IllegalArgumentException("Unsupported value at " + path + ": " + value);
        }
        if (value == null || value instanceof String || value instanceof Number
                || value instanceof Boolean) {
            return;
        }
        if (value instanceof Map) {
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
                if (!(entry.getKey() instanceof String)) {
                    throw new IllegalArgumentException(
                            "Unsupported key in " + path + ": " + entry.getKey());
                }
                requireSupported(path + "." + entry.getKey(), entry.getValue());
            }
            return;
        }
        if (value instanceof List) {
            final List<?> list = (List<?>) value;
            for (int i = 0; i < list.size(); i++) {
                requireSupported(path + "[" + i + "]", list.get(i));
            }
            return;
        }
        throw new IllegalArgumentException("Unsupported value at " + path + ": "
                + value.getClass().getName());
    }

    static final class ParcelAdapter
            implements com.ryanharter.auto.value.parcel.TypeAdapter<Map<String, Object>> {
        @SuppressWarnings("unchecked")
        @Override
        public Map<String, Object> fromParcel(Parcel in) {
            return in.readHashMap(MetadataUtils.class.getClassLoader());
        }

        @Override
        public void toParcel(Map<String, Object> value, Parcel dest) {
            dest.writeMap(value);
        }
    }
}
