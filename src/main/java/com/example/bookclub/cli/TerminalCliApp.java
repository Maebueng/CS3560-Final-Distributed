package com.example.bookclub.cli;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Scanner;

public class TerminalCliApp {
    public static void main(String[] args) throws Exception {
        String shelvesUrl = System.getenv().getOrDefault("SHELVES_URL", "http://localhost:7001");
        String catalogUrl = System.getenv().getOrDefault("CATALOG_URL", "http://localhost:7002");
        String activityUrl = System.getenv().getOrDefault("ACTIVITY_URL", "http://localhost:7003");

        HttpClient client = HttpClient.newHttpClient();
        Scanner scanner = new Scanner(System.in);
        System.out.println("Book Club CLI ready. Commands: shelves | add-shelf <bookId> <status> <page> <total> | review <bookId> <rating> <comment> | search <query> | stats | exit");

        while (scanner.hasNextLine()) {
            String line = scanner.nextLine().trim();
            if (line.isEmpty()) continue;
            if ("exit".equalsIgnoreCase(line)) break;

            String[] parts = line.split("\\s+", 5);
            switch (parts[0].toLowerCase()) {
                case "shelves" -> sendGet(client, shelvesUrl + "/shelves");
                case "stats" -> sendGet(client, activityUrl + "/stats");
                case "search" -> sendGet(client, catalogUrl + "/catalog/search?q=" + (parts.length > 1 ? parts[1] : "java"));
                case "add-shelf" -> {
                    String body = String.format("{\"bookId\":\"%s\",\"status\":\"%s\",\"currentPage\":%s,\"totalPages\":%s}",
                            parts[1], parts[2], parts[3], parts[4]);
                    sendPost(client, shelvesUrl + "/shelves", body);
                }
                case "review" -> {
                    String body = String.format("{\"bookId\":\"%s\",\"reviewer\":\"cli-user\",\"rating\":%s,\"comment\":\"%s\"}",
                            parts[1], parts[2], parts.length > 3 ? parts[3] : "");
                    sendPost(client, shelvesUrl + "/reviews", body);
                }
                default -> System.out.println("Unknown command.");
            }
        }
    }

    private static void sendGet(HttpClient client, String url) throws Exception {
        HttpResponse<String> resp = client.send(HttpRequest.newBuilder(URI.create(url)).GET().build(), HttpResponse.BodyHandlers.ofString());
        System.out.println("[" + resp.statusCode() + "] " + resp.body());
    }

    private static void sendPost(HttpClient client, String url, String json) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
        System.out.println("[" + resp.statusCode() + "] " + resp.body());
    }
}