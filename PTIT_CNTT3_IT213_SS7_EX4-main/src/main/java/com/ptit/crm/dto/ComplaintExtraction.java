package com.ptit.crm.dto;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * Java Record định nghĩa cấu trúc dữ liệu bóc tách từ khiếu nại của khách hàng.
 */
public record ComplaintExtraction(
    @JsonPropertyDescription("Mã đơn hàng chuẩn hóa không chứa dấu #")
    String orderCode,

    @JsonPropertyDescription("Loại sự cố chuẩn hóa: LATE_DELIVERY, DAMAGED_GOODS, WRONG_ITEM, REFUND_REQUEST, OTHER")
    String issueType,

    @JsonPropertyDescription("Số giờ bị trễ hẹn giao hàng quy đổi sang giờ nguyên")
    int delayHours,

    @JsonPropertyDescription("Nguyện vọng/yêu cầu cụ thể của khách hàng")
    String customerDemand,

    @JsonPropertyDescription("Cờ đánh dấu sự vụ khẩn cấp cần can thiệp từ quản lý")
    boolean requiresUrgentEscalation
) {}
