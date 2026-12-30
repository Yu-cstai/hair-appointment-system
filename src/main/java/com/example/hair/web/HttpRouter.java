package com.example.hair.web;

import com.example.hair.domain.Appointment;
import com.example.hair.domain.CreateAppointmentRequest;
import com.example.hair.domain.ServiceItem;
import com.example.hair.domain.Stylist;
import com.example.hair.service.ApiException;
import com.example.hair.service.AppointmentService;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class HttpRouter implements HttpHandler {
    private final AppointmentService appointmentService;

    public HttpRouter(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        addCorsHeaders(exchange.getResponseHeaders());
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            return;
        }

        try {
            URI uri = exchange.getRequestURI();
            String path = uri.getPath();
            String method = exchange.getRequestMethod().toUpperCase();

            if ("GET".equals(method) && ("/".equals(path) || "/index.html".equals(path))) {
                sendHtml(exchange, loadIndexPage());
                return;
            }
            if ("GET".equals(method) && "/health".equals(path)) {
                sendJson(exchange, 200, "{\"status\":\"UP\",\"service\":\"hair-appointment\"}");
                return;
            }
            if ("GET".equals(method) && "/api/services".equals(path)) {
                sendJson(exchange, 200, servicesJson(appointmentService.listServices()));
                return;
            }
            if ("GET".equals(method) && "/api/stylists".equals(path)) {
                sendJson(exchange, 200, stylistsJson(appointmentService.listStylists()));
                return;
            }
            if ("GET".equals(method) && "/api/slots".equals(path)) {
                Map<String, String> query = queryParameters(uri.getRawQuery());
                LocalDate date = parseDate(required(query, "date"), "date");
                int stylistId = parseInt(required(query, "stylistId"), "stylistId");
                int serviceId = parseInt(query.getOrDefault("serviceId", "1"), "serviceId");
                sendJson(exchange, 200, slotsJson(date, stylistId, serviceId,
                        appointmentService.availableSlots(date, stylistId, serviceId)));
                return;
            }
            if ("POST".equals(method) && "/api/appointments".equals(path)) {
                Map<String, String> data = JsonUtil.parseFlatObject(readBody(exchange));
                String requestId = firstNonBlank(data.get("requestId"),
                        exchange.getRequestHeaders().getFirst("Idempotency-Key"));
                CreateAppointmentRequest request = new CreateAppointmentRequest(
                        requestId,
                        data.get("customerName"),
                        data.get("phone"),
                        parseInt(data.get("serviceId"), "serviceId"),
                        parseInt(data.get("stylistId"), "stylistId"),
                        parseDate(data.get("date"), "date"),
                        parseTime(data.get("startTime"), "startTime")
                );
                Appointment created = appointmentService.createAppointment(request);
                sendJson(exchange, 201, appointmentJson(created));
                return;
            }
            if ("GET".equals(method) && "/api/appointments".equals(path)) {
                Map<String, String> query = queryParameters(uri.getRawQuery());
                List<Appointment> appointments = appointmentService.findByPhone(query.get("phone"));
                sendJson(exchange, 200, appointmentsJson(appointments));
                return;
            }
            if ("POST".equals(method) && path.matches("/api/appointments/\\d+/cancel")) {
                String[] pieces = path.split("/");
                long id = Long.parseLong(pieces[3]);
                sendJson(exchange, 200, appointmentJson(appointmentService.cancelAppointment(id)));
                return;
            }
            if ("GET".equals(method) && path.matches("/api/appointments/\\d+")) {
                String[] pieces = path.split("/");
                long id = Long.parseLong(pieces[3]);
                sendJson(exchange, 200, appointmentJson(appointmentService.findById(id)));
                return;
            }
            sendJson(exchange, 404, errorJson("接口不存在"));
        } catch (ApiException exception) {
            sendJson(exchange, exception.getStatusCode(), errorJson(exception.getMessage()));
        } catch (DateTimeParseException | NumberFormatException exception) {
            sendJson(exchange, 400, errorJson("请求参数格式不正确"));
        } catch (Exception exception) {
            exception.printStackTrace();
            sendJson(exchange, 500, errorJson("服务器内部错误"));
        } finally {
            exchange.close();
        }
    }

    private String readBody(HttpExchange exchange) throws IOException {
        try (InputStream input = exchange.getRequestBody()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private String loadIndexPage() throws IOException {
        Path path = Paths.get("web", "index.html");
        if (Files.exists(path)) {
            return Files.readString(path, StandardCharsets.UTF_8);
        }
        return "<h1>Hair Appointment</h1><p>web/index.html not found</p>";
    }

    private void sendHtml(HttpExchange exchange, String html) throws IOException {
        byte[] body = html.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        exchange.sendResponseHeaders(200, body.length);
        exchange.getResponseBody().write(body);
    }

    private void sendJson(HttpExchange exchange, int status, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }

    private void addCorsHeaders(Headers headers) {
        headers.set("Access-Control-Allow-Origin", "*");
        headers.set("Access-Control-Allow-Methods", "GET,POST,OPTIONS");
        headers.set("Access-Control-Allow-Headers", "Content-Type,Idempotency-Key");
    }

    private Map<String, String> queryParameters(String rawQuery) {
        Map<String, String> result = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isEmpty()) {
            return result;
        }
        for (String pair : rawQuery.split("&")) {
            String[] parts = pair.split("=", 2);
            String key = urlDecode(parts[0]);
            String value = parts.length == 2 ? urlDecode(parts[1]) : "";
            result.put(key, value);
        }
        return result;
    }

    private String urlDecode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private String required(Map<String, String> values, String name) {
        String value = values.get(name);
        if (value == null || value.trim().isEmpty()) {
            throw new ApiException(400, "缺少参数 " + name);
        }
        return value;
    }

    private int parseInt(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new ApiException(400, "缺少参数 " + name);
        }
        return Integer.parseInt(value);
    }

    private LocalDate parseDate(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new ApiException(400, "缺少参数 " + name);
        }
        return LocalDate.parse(value);
    }

    private LocalTime parseTime(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new ApiException(400, "缺少参数 " + name);
        }
        return LocalTime.parse(value.length() == 5 ? value + ":00" : value);
    }

    private String firstNonBlank(String first, String second) {
        return first != null && !first.trim().isEmpty() ? first : second;
    }

    private String servicesJson(List<ServiceItem> services) {
        List<String> items = new ArrayList<>();
        for (ServiceItem item : services) {
            items.add("{\"id\":" + item.getId()
                    + ",\"name\":" + JsonUtil.quote(item.getName())
                    + ",\"durationMinutes\":" + item.getDurationMinutes()
                    + ",\"price\":" + formatMoney(item.getPriceFen()) + "}");
        }
        return "{\"data\":[" + String.join(",", items) + "]}";
    }

    private String stylistsJson(List<Stylist> stylists) {
        List<String> items = new ArrayList<>();
        for (Stylist stylist : stylists) {
            items.add("{\"id\":" + stylist.getId()
                    + ",\"name\":" + JsonUtil.quote(stylist.getName())
                    + ",\"specialty\":" + JsonUtil.quote(stylist.getSpecialty()) + "}");
        }
        return "{\"data\":[" + String.join(",", items) + "]}";
    }

    private String slotsJson(LocalDate date, int stylistId, int serviceId,
                             List<Map<String, Object>> slots) {
        List<String> items = new ArrayList<>();
        for (Map<String, Object> slot : slots) {
            items.add("{\"start\":" + JsonUtil.quote(String.valueOf(slot.get("start")))
                    + ",\"end\":" + JsonUtil.quote(String.valueOf(slot.get("end")))
                    + ",\"available\":" + slot.get("available") + "}");
        }
        return "{\"date\":" + JsonUtil.quote(date.toString())
                + ",\"stylistId\":" + stylistId
                + ",\"serviceId\":" + serviceId
                + ",\"data\":[" + String.join(",", items) + "]}";
    }

    private String appointmentsJson(List<Appointment> appointments) {
        List<String> items = new ArrayList<>();
        for (Appointment appointment : appointments) {
            items.add(appointmentJson(appointment));
        }
        return "{\"data\":[" + String.join(",", items) + "]}";
    }

    private String appointmentJson(Appointment appointment) {
        return "{\"id\":" + appointment.getId()
                + ",\"requestId\":" + JsonUtil.quote(appointment.getRequestId())
                + ",\"customerName\":" + JsonUtil.quote(appointment.getCustomerName())
                + ",\"phone\":" + JsonUtil.quote(appointment.getPhone())
                + ",\"serviceId\":" + appointment.getServiceId()
                + ",\"stylistId\":" + appointment.getStylistId()
                + ",\"date\":" + JsonUtil.quote(appointment.getDate().toString())
                + ",\"startTime\":" + JsonUtil.quote(appointment.getStartTime().toString())
                + ",\"endTime\":" + JsonUtil.quote(appointment.getEndTime().toString())
                + ",\"amount\":" + formatMoney(appointment.getAmountFen())
                + ",\"status\":" + JsonUtil.quote(appointment.getStatus().name())
                + ",\"createdAt\":" + JsonUtil.quote(appointment.getCreatedAt().toString()) + "}";
    }

    private String formatMoney(int fen) {
        return String.format(java.util.Locale.ROOT, "%.2f", fen / 100.0);
    }

    private String errorJson(String message) {
        return "{\"error\":\"" + JsonUtil.escape(message == null ? "请求失败" : message) + "\"}";
    }
}
