public final class ErrorMessages {
    private ErrorMessages() {}

    public static Integer parseLineNumber(String message) {
        if (message == null) {
            return null;
        }
        String key = "line ";
        int idx = message.indexOf(key);
        while (idx >= 0) {
            int start = idx + key.length();
            int end = start;
            while (end < message.length() && Character.isDigit(message.charAt(end))) {
                end++;
            }
            if (end > start) {
                try {
                    return Integer.parseInt(message.substring(start, end));
                } catch (NumberFormatException ignored) {
                }
            }
            idx = message.indexOf(key, idx + 1);
        }
        return null;
    }

    public static String friendly(Throwable ex) {
        if (ex == null) {
            return "Unknown error";
        }
        String msg = ex.getMessage();
        if (msg != null && !msg.isBlank()) {
            return msg;
        }
        return ex.getClass().getSimpleName();
    }
}
