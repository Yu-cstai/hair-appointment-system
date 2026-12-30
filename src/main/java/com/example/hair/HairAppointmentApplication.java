package com.example.hair;

import com.example.hair.service.AppointmentService;
import com.example.hair.web.HttpRouter;
import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

public final class HairAppointmentApplication {
    private HairAppointmentApplication() {
    }

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        AppointmentService appointmentService = new AppointmentService();
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/", new HttpRouter(appointmentService));
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();
        System.out.println("Hair Appointment System is running at http://localhost:" + port);
        System.out.println("Press Ctrl+C to stop.");
    }
}
