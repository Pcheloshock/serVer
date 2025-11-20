import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

class PostsHandler implements HttpHandler {
    private static final Charset DEFAULT_CHARSET = StandardCharsets.UTF_8;

    private final List<Post> posts;

    public PostsHandler(List<Post> posts) {
        this.posts = posts;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        Endpoint endpoint = getEndpoint(exchange.getRequestURI().getPath(), exchange.getRequestMethod());

        switch (endpoint) {
            case GET_POSTS: {
                handleGetPosts(exchange);
                break;
            }
            case GET_COMMENTS: {
                handleGetComments(exchange);
                break;
            }
            case POST_COMMENT: {
                handlePostComments(exchange);
                break;
            }
            default:
                writeResponse(exchange, "Такого эндпоинта не существует", 404);
        }
    }

    private void handlePostComments(HttpExchange exchange) throws IOException {
        // реализуйте обработку запроса на добавление комментария

        // извлеките идентификатор поста и обработайте исключительные ситуации
        Optional<Integer> postIdOpt = getPostId(exchange);
        if (postIdOpt.isEmpty()) {
            writeResponse(exchange, "Некорректный идентификатор поста", 400);
            return;
        }
        int postId = postIdOpt.get();

        // найдем пост по идентификатору
        Optional<Post> postOpt = posts.stream()
                .filter(post -> post.getId() == postId)
                .findFirst();

        if (postOpt.isEmpty()) {
            writeResponse(exchange, "Пост с идентификатором " + postId + " не найден", 404);
            return;
        }

        // получите комментарий из тела запроса
        // не забудьте обработать исключительные ситуации
        Optional<Comment> commentOpt = parseComment(exchange.getRequestBody());
        if (commentOpt.isEmpty()) {
            writeResponse(exchange, "Поля комментария не могут быть пустыми", 400);
            return;
        }
        Comment comment = commentOpt.get();

        // проверяем, что поля комментария не пустые
        if (comment.getUser().trim().isEmpty() || comment.getText().trim().isEmpty()) {
            writeResponse(exchange, "Поля комментария не могут быть пустыми", 400);
            return;
        }

        // добавьте комментарий к указанном посту
        postOpt.get().addComment(comment);
        writeResponse(exchange, "Комментарий добавлен", 201);
    }

    private Optional<Comment> parseComment(InputStream bodyInputStream) throws IOException {
        // реализуйте код, разбирающий тело запроса и конструирующий объект комментария

        // Читаем тело запроса
        String body = new String(bodyInputStream.readAllBytes(), DEFAULT_CHARSET);

        // Если тело пустое, возвращаем empty
        if (body == null || body.trim().isEmpty()) {
            return Optional.empty();
        }

        /* Проанализируйте тело запроса и получите из него имя пользователя и текст комментария.
           Вам могут помочь методы indexOf и substring класса String. */
        String[] lines = body.split("\n", 2); // Разделяем на 2 части: первая строка и остальное

        // Если есть только одна строка или вторая строка пустая
        if (lines.length < 2 || lines[1].trim().isEmpty()) {
            return Optional.empty();
        }

        String user = lines[0].trim();
        String text = lines[1].trim();

        return Optional.of(new Comment(user, text));
    }

    private void handleGetPosts(HttpExchange exchange) throws IOException {
        String response = posts.stream()
                .map(Post::toString)
                .collect(Collectors.joining("\n"));
        writeResponse(exchange, response, 200);
    }

    private void handleGetComments(HttpExchange exchange) throws IOException {
        Optional<Integer> postIdOpt = getPostId(exchange);
        if (postIdOpt.isEmpty()) {
            writeResponse(exchange, "Некорректный идентификатор поста", 400);
            return;
        }
        int postId = postIdOpt.get();

        for (Post post : posts) {
            if (post.getId() == postId) {
                String response = post.getComments().stream()
                        .map(Comment::toString)
                        .collect(Collectors.joining("\n"));
                writeResponse(exchange, response, 200);
                return;
            }
        }

        writeResponse(exchange, "Пост с идентификатором " + postId + " не найден", 404);
    }

    private Optional<Integer> getPostId(HttpExchange exchange) {
        String[] pathParts = exchange.getRequestURI().getPath().split("/");
        try {
            return Optional.of(Integer.parseInt(pathParts[2]));
        } catch (NumberFormatException exception) {
            return Optional.empty();
        }
    }

    private Endpoint getEndpoint(String requestPath, String requestMethod) {
        String[] pathParts = requestPath.split("/");

        if (pathParts.length == 2 && pathParts[1].equals("posts")) {
            return Endpoint.GET_POSTS;
        }
        if (pathParts.length == 4 && pathParts[1].equals("posts") && pathParts[3].equals("comments")) {
            if (requestMethod.equals("GET")) {
                return Endpoint.GET_COMMENTS;
            }
            if (requestMethod.equals("POST")) {
                return Endpoint.POST_COMMENT;
            }
        }
        return Endpoint.UNKNOWN;
    }

    private void writeResponse(HttpExchange exchange,
                               String responseString,
                               int responseCode) throws IOException {
        try (OutputStream os = exchange.getResponseBody()) {
            exchange.sendResponseHeaders(responseCode, 0);
            os.write(responseString.getBytes(DEFAULT_CHARSET));
        }
        exchange.close();
    }
}