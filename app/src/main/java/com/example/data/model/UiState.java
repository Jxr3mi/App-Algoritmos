package com.example.data.model;

public interface UiState<T> {
    final class Loading<T> implements UiState<T> {
        public Loading() {
        }
    }

    final class Success<T> implements UiState<T> {
        private final T data;

        public Success(T data) {
            this.data = data;
        }

        public T getData() {
            return data;
        }
    }

    final class Error<T> implements UiState<T> {
        private final String message;

        public Error(String message) {
            this.message = message;
        }

        public String getMessage() {
            return message;
        }
    }
}
