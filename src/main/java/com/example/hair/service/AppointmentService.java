package com.example.hair.service;

import com.example.hair.domain.Appointment;
import com.example.hair.domain.AppointmentStatus;
import com.example.hair.domain.CreateAppointmentRequest;
import com.example.hair.domain.ServiceItem;
import com.example.hair.domain.Stylist;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Core domain service. The in-memory repository keeps the demo runnable with JDK 11 alone.
 * A production implementation can replace the maps with MySQL repositories and keep the
 * same validation and transaction boundaries.
 */
public final class AppointmentService {
    private static final LocalTime OPENING_TIME = LocalTime.of(9, 0);
    private static final LocalTime CLOSING_TIME = LocalTime.of(18, 0);
    private static final int SLOT_MINUTES = 30;

    private final Map<Integer, ServiceItem> services = new LinkedHashMap<>();
    private final Map<Integer, Stylist> stylists = new LinkedHashMap<>();
    private final Map<Long, Appointment> appointments = new ConcurrentHashMap<>();
    private final Map<String, Long> requestIndex = new ConcurrentHashMap<>();
    private final AtomicLong idSequence = new AtomicLong(1000);
    private final ReentrantLock bookingLock = new ReentrantLock();

    public AppointmentService() {
        services.put(1, new ServiceItem(1, "精剪造型", 60, 6800));
        services.put(2, new ServiceItem(2, "洗剪吹", 45, 4500));
        services.put(3, new ServiceItem(3, "儿童理发", 30, 3000));
        services.put(4, new ServiceItem(4, "烫染护理", 120, 19800));

        stylists.put(1, new Stylist(1, "林师傅", "男士造型"));
        stylists.put(2, new Stylist(2, "周老师", "染烫护理"));
        stylists.put(3, new Stylist(3, "小雨", "儿童理发"));
    }

    public List<ServiceItem> listServices() {
        return new ArrayList<>(services.values());
    }

    public List<Stylist> listStylists() {
        return new ArrayList<>(stylists.values());
    }

    public List<Map<String, Object>> availableSlots(LocalDate date, int stylistId, int serviceId) {
        requireDate(date);
        Stylist stylist = stylists.get(stylistId);
        ServiceItem service = services.get(serviceId);
        if (stylist == null) {
            throw new ApiException(404, "理发师不存在");
        }
        if (service == null) {
            throw new ApiException(404, "服务项目不存在");
        }

        List<Map<String, Object>> result = new ArrayList<>();
        LocalTime cursor = OPENING_TIME;
        while (!cursor.plusMinutes(service.getDurationMinutes()).isAfter(CLOSING_TIME)) {
            LocalTime end = cursor.plusMinutes(service.getDurationMinutes());
            Map<String, Object> slot = new LinkedHashMap<>();
            slot.put("start", cursor.toString());
            slot.put("end", end.toString());
            slot.put("available", isSlotAvailable(date, cursor, end, stylistId, null));
            result.add(slot);
            cursor = cursor.plusMinutes(SLOT_MINUTES);
        }
        return result;
    }

    public Appointment createAppointment(CreateAppointmentRequest request) {
        validateRequest(request);

        bookingLock.lock();
        try {
            String requestId = normalizedRequestId(request.getRequestId());
            if (requestId != null) {
                Long existingId = requestIndex.get(requestId);
                if (existingId != null) {
                    Appointment existing = appointments.get(existingId);
                    if (existing != null) {
                        return existing;
                    }
                }
            }

            ServiceItem service = services.get(request.getServiceId());
            LocalTime end = request.getStartTime().plusMinutes(service.getDurationMinutes());
            if (!isSlotAvailable(request.getDate(), request.getStartTime(), end,
                    request.getStylistId(), request.getPhone())) {
                throw new ApiException(409, "该时间段已被预约，或顾客已有冲突预约");
            }

            long id = idSequence.incrementAndGet();
            Appointment appointment = new Appointment(
                    id,
                    requestId,
                    request.getCustomerName().trim(),
                    request.getPhone().trim(),
                    request.getServiceId(),
                    request.getStylistId(),
                    request.getDate(),
                    request.getStartTime(),
                    end,
                    service.getPriceFen(),
                    LocalDateTime.now()
            );
            appointments.put(id, appointment);
            if (requestId != null) {
                requestIndex.put(requestId, id);
            }
            return appointment;
        } finally {
            bookingLock.unlock();
        }
    }

    public Appointment cancelAppointment(long id) {
        bookingLock.lock();
        try {
            Appointment appointment = appointments.get(id);
            if (appointment == null) {
                throw new ApiException(404, "预约不存在");
            }
            if (appointment.getStatus() != AppointmentStatus.BOOKED) {
                throw new ApiException(409, "当前预约不能取消");
            }
            appointment.setStatus(AppointmentStatus.CANCELLED);
            return appointment;
        } finally {
            bookingLock.unlock();
        }
    }

    public List<Appointment> findByPhone(String phone) {
        if (phone == null || phone.trim().isEmpty()) {
            throw new ApiException(400, "请提供手机号");
        }
        List<Appointment> result = new ArrayList<>();
        for (Appointment appointment : appointments.values()) {
            if (appointment.getPhone().equals(phone.trim())) {
                result.add(appointment);
            }
        }
        result.sort(Comparator.comparing(Appointment::getDate)
                .thenComparing(Appointment::getStartTime).reversed());
        return result;
    }

    public Appointment findById(long id) {
        Appointment appointment = appointments.get(id);
        if (appointment == null) {
            throw new ApiException(404, "预约不存在");
        }
        return appointment;
    }

    private void validateRequest(CreateAppointmentRequest request) {
        if (request == null) {
            throw new ApiException(400, "请求体不能为空");
        }
        if (isBlank(request.getCustomerName()) || request.getCustomerName().trim().length() > 30) {
            throw new ApiException(400, "顾客姓名长度应为 1 到 30 个字符");
        }
        if (request.getPhone() == null || !request.getPhone().matches("^1[3-9]\\d{9}$")) {
            throw new ApiException(400, "手机号格式不正确");
        }
        if (!services.containsKey(request.getServiceId())) {
            throw new ApiException(404, "服务项目不存在");
        }
        if (!stylists.containsKey(request.getStylistId())) {
            throw new ApiException(404, "理发师不存在");
        }
        requireDate(request.getDate());
        if (request.getStartTime() == null) {
            throw new ApiException(400, "预约时间不能为空");
        }
        if (request.getStartTime().getMinute() % SLOT_MINUTES != 0 || request.getStartTime().getSecond() != 0) {
            throw new ApiException(400, "预约时间必须在 30 分钟时间格上");
        }
        ServiceItem service = services.get(request.getServiceId());
        if (request.getStartTime().isBefore(OPENING_TIME)
                || request.getStartTime().plusMinutes(service.getDurationMinutes()).isAfter(CLOSING_TIME)) {
            throw new ApiException(400, "预约时间必须在 09:00 到 18:00 营业时间内");
        }
        if (request.getDate().equals(LocalDate.now())
                && request.getStartTime().isBefore(LocalTime.now().withSecond(0).withNano(0))) {
            throw new ApiException(400, "不能预约已经过去的时间");
        }
    }

    private void requireDate(LocalDate date) {
        if (date == null) {
            throw new ApiException(400, "预约日期不能为空");
        }
        if (date.isBefore(LocalDate.now())) {
            throw new ApiException(400, "不能预约过去的日期");
        }
        if (date.isAfter(LocalDate.now().plusDays(60))) {
            throw new ApiException(400, "预约日期最多提前 60 天");
        }
    }

    private boolean isSlotAvailable(LocalDate date, LocalTime start, LocalTime end,
                                    int stylistId, String phone) {
        for (Appointment appointment : appointments.values()) {
            if (appointment.getStatus() != AppointmentStatus.BOOKED || !appointment.getDate().equals(date)) {
                continue;
            }
            boolean overlap = start.isBefore(appointment.getEndTime())
                    && end.isAfter(appointment.getStartTime());
            if (!overlap) {
                continue;
            }
            if (appointment.getStylistId() == stylistId) {
                return false;
            }
            if (phone != null && appointment.getPhone().equals(phone.trim())) {
                return false;
            }
        }
        return true;
    }

    private boolean isBlank(String text) {
        return text == null || text.trim().isEmpty();
    }

    private String normalizedRequestId(String requestId) {
        if (requestId == null) {
            return null;
        }
        String trimmed = requestId.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
