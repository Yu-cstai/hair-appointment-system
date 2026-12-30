package com.example.hair.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public final class Appointment {
    private final long id;
    private final String requestId;
    private final String customerName;
    private final String phone;
    private final int serviceId;
    private final int stylistId;
    private final LocalDate date;
    private final LocalTime startTime;
    private final LocalTime endTime;
    private final int amountFen;
    private final LocalDateTime createdAt;
    private AppointmentStatus status;

    public Appointment(long id, String requestId, String customerName, String phone,
                       int serviceId, int stylistId, LocalDate date,
                       LocalTime startTime, LocalTime endTime, int amountFen,
                       LocalDateTime createdAt) {
        this.id = id;
        this.requestId = requestId;
        this.customerName = customerName;
        this.phone = phone;
        this.serviceId = serviceId;
        this.stylistId = stylistId;
        this.date = date;
        this.startTime = startTime;
        this.endTime = endTime;
        this.amountFen = amountFen;
        this.createdAt = createdAt;
        this.status = AppointmentStatus.BOOKED;
    }

    public long getId() {
        return id;
    }

    public String getRequestId() {
        return requestId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getPhone() {
        return phone;
    }

    public int getServiceId() {
        return serviceId;
    }

    public int getStylistId() {
        return stylistId;
    }

    public LocalDate getDate() {
        return date;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public int getAmountFen() {
        return amountFen;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public void setStatus(AppointmentStatus status) {
        this.status = status;
    }
}
