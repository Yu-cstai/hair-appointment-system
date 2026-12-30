package com.example.hair.service;

import com.example.hair.domain.Appointment;
import com.example.hair.domain.AppointmentStatus;
import com.example.hair.domain.CreateAppointmentRequest;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 主流程测试。不依赖任何第三方库，直接断言 AppointmentService 的行为。
 *
 * <p>覆盖场景：成功预约、重复 requestId 幂等、同一理发师时间冲突、同一顾客时间冲突、
 * 取消后释放时间段并可再次预约、输入校验。</p>
 */
public final class AppointmentServiceMainTest {
    private static int passed = 0;
    private static int failed = 0;

    private AppointmentServiceMainTest() {
    }

    public static void main(String[] args) {
        AppointmentService service = new AppointmentService();
        // 使用未来日期，避免“不能预约过去时间”的校验干扰。
        LocalDate date = LocalDate.now().plusDays(5);
        LocalTime ten = LocalTime.of(10, 0);

        section("1. 成功预约");
        Appointment first = service.createAppointment(
                req("req-001", "张三", "13800000001", 1, 1, date, ten));
        check("预约创建成功", first != null);
        check("状态为 BOOKED", first.getStatus() == AppointmentStatus.BOOKED);
        check("服务时长为 60 分钟，结束时间为 11:00",
                LocalTime.of(11, 0).equals(first.getEndTime()));

        section("2. 重复 requestId 幂等");
        Appointment duplicate = service.createAppointment(
                req("req-001", "张三", "13800000001", 1, 1, date, ten));
        check("重复 requestId 返回同一预约 id", duplicate.getId() == first.getId());
        check("重复 requestId 不产生新预约",
                service.findByPhone("13800000001").size() == 1);

        section("3. 同一理发师时间冲突");
        expectApiError(service, req("req-002", "李四", "13800000002", 1, 1, date,
                LocalTime.of(10, 30)), 409, "同一理发师重叠时间被拒绝");

        section("4. 同一顾客时间冲突（不同理发师）");
        expectApiError(service, req("req-003", "张三", "13800000001", 2, 2, date,
                LocalTime.of(10, 30)), 409, "同一顾客重叠时间被拒绝");

        section("5. 取消后释放时间段并可再次预约");
        Appointment cancelled = service.cancelAppointment(first.getId());
        check("取消后状态为 CANCELLED", cancelled.getStatus() == AppointmentStatus.CANCELLED);
        boolean slotAvailableAfterCancel = service.availableSlots(date, 1, 1).stream()
                .filter(slot -> "10:00".equals(String.valueOf(slot.get("start"))))
                .findFirst()
                .map(slot -> Boolean.TRUE.equals(slot.get("available")))
                .orElse(false);
        check("取消后 10:00 时间段变为可用", slotAvailableAfterCancel);
        Appointment rebook = service.createAppointment(
                req("req-004", "李四", "13800000002", 1, 1, date, ten));
        check("取消后可以再次预约同一时间段", rebook != null);
        expectCancelError(service, first.getId(), 409, "重复取消同一预约被拒绝");

        section("6. 输入校验");
        expectApiError(service, req("req-007", "王五", "12800000001", 1, 1, date, ten),
                400, "非法手机号被拒绝");
        expectApiError(service, req("req-008", "王五", "13800000003", 1, 1,
                LocalDate.now().minusDays(1), ten), 400, "过去日期被拒绝");
        expectApiError(service, req("req-009", "王五", "13800000003", 1, 1, date,
                LocalTime.of(10, 15)), 400, "非 30 分钟时间格被拒绝");
        expectApiError(service, req("req-010", "王五", "13800000003", 999, 1, date, ten),
                404, "不存在的服务被拒绝");
        expectApiError(service, req("req-011", "王五", "13800000003", 1, 999, date, ten),
                404, "不存在的理发师被拒绝");
        expectApiError(service, req("req-012", "", "13800000003", 1, 1, date, ten),
                400, "空姓名被拒绝");

        System.out.println();
        System.out.println("测试结果：通过 " + passed + " 项，失败 " + failed + " 项");
        if (failed > 0) {
            System.out.println("存在失败用例，退出码 1");
            System.exit(1);
        }
        System.out.println("全部通过，退出码 0");
    }

    private static CreateAppointmentRequest req(String requestId, String customerName, String phone,
                                                int serviceId, int stylistId, LocalDate date,
                                                LocalTime startTime) {
        return new CreateAppointmentRequest(requestId, customerName, phone, serviceId, stylistId,
                date, startTime);
    }

    private static void section(String title) {
        System.out.println();
        System.out.println("== " + title + " ==");
    }

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("  [PASS] " + name);
        } else {
            failed++;
            System.out.println("  [FAIL] " + name);
        }
    }

    private static void checkEquals(String name, Object expected, Object actual) {
        boolean equal = expected == null ? actual == null : expected.equals(actual);
        check(name + "（期望 " + expected + "，实际 " + actual + "）", equal);
    }

    private static void expectApiError(AppointmentService service, CreateAppointmentRequest request,
                                       int expectedStatus, String name) {
        try {
            Appointment created = service.createAppointment(request);
            failed++;
            System.out.println("  [FAIL] " + name + "：应当抛出 ApiException(" + expectedStatus
                    + ")，实际创建成功 id=" + created.getId());
        } catch (ApiException e) {
            checkEquals(name, expectedStatus, e.getStatusCode());
        }
    }

    private static void expectCancelError(AppointmentService service, long id,
                                          int expectedStatus, String name) {
        try {
            Appointment cancelled = service.cancelAppointment(id);
            failed++;
            System.out.println("  [FAIL] " + name + "：应当抛出 ApiException(" + expectedStatus
                    + ")，实际返回状态 " + cancelled.getStatus());
        } catch (ApiException e) {
            checkEquals(name, expectedStatus, e.getStatusCode());
        }
    }
}
