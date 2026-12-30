package com.example.hair.domain;

import java.time.LocalDate;
import java.time.LocalTime;

public final class CreateAppointmentRequest {
    private final String requestId;
    private final String customerName;
    private final String phone;
    private final int serviceId;
    private final int stylistId;
    private final LocalDate date;
    private final LocalTime startTime;

    public CreateAppointmentRequest(String requestId, String customerName, String phone,
                                    int serviceId, int stylistId, LocalDate date,
                                    LocalTime startTime) {
        this.requestId = requestId;
        this.customerName = customerName;
        this.phone = phone;
        this.serviceId = serviceId;
        this.stylistId = stylistId;
        this.date = date;
        this.startTime = startTime;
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
}
