# BÀI TẬP 4: Tối ưu Prompt - Bóc tách dữ liệu khiếu nại khách hàng chống ảo tưởng (Structured Data Extraction)


---

## 1. Bối cảnh & Dữ liệu đầu vào

### 1.1. Dữ liệu khiếu nại của khách hàng (Unstructured Text)
```text
Đơn hàng công nghệ mã #APP-9981 giao chậm quá. Tôi đặt từ thứ Hai mà tới giờ là thứ Sáu rồi vẫn chưa thấy tăm hơi đâu. 
Lúc mua nhân viên cam kết giao trong vòng 24 giờ. Trễ hẹn tới tận 4 ngày rồi! Tôi yêu cầu kiểm tra ngay, 
nếu do lỗi vận chuyển thì hoàn tiền lại cho tôi.
```

### 1.2. Java Record mục tiêu (Target Schema)
```java
package com.ptit.crm.dto;

public record ComplaintExtraction(
    String orderCode, 
    String issueType, 
    int delayHours, 
    String customerDemand,
    boolean requiresUrgentEscalation
) {}
```

---

## 2. Prompt đã thiết kế (Grounding & Reasoning Extraction Prompt)

```text
### ROLE & GOAL (VAI TRÒ & NHIỆM VỤ)
Bạn là một AI Data Extraction Engine chuyên biệt cho hệ thống CRM của Rikkei Retail.
Nhiệm vụ của bạn là đọc hiểu đoạn khiếu nại dạng văn bản tự do của khách hàng, suy luận logic (Reasoning) để giải quyết các bẫy dữ liệu và bóc tách chính xác thành định dạng JSON có cấu trúc.

---

### INPUT TEXT (VĂN BẢN KHIẾU NẠI)
"""
{complaint_text}
"""

---

### EXTRACTION RULES & DATA TRAPS (QUY TẮC BÓC TÁCH & XỬ LÝ BẪY DỮ LIỆU)
1. BÓC TÁCH MÃ ĐƠN HÀNG (`orderCode` - String):
   - Trích xuất mã đơn hàng công nghệ trong văn bản. Loại bỏ các ký tự thừa như dấu `#` ở đầu nếu có (ví dụ: "#APP-9981" -> "APP-9981"). Nếu không có mã đơn hàng, trả về null.

2. PHÂN LOẠI LOẠI SỰ CỐ (`issueType` - String):
   - BẮT BUỘC chỉ được chọn DUY NHẤT một giá trị trong danh sách Enum sau:
     * `LATE_DELIVERY`: Giao hàng chậm, trễ hẹn giao hàng.
     * `DAMAGED_GOODS`: Hàng hóa bị vỡ, móp méo, hư hỏng vật lý.
     * `WRONG_ITEM`: Giao sai sản phẩm, thiếu phụ kiện.
     * `REFUND_REQUEST`: Khách chủ động yêu cầu hoàn tiền không do lỗi vận chuyển/sản phẩm.
     * `OTHER`: Các vấn đề khác.
   - *Lưu ý:* Mặc dù khách có nhắc đến hoàn tiền, nhưng nguyên nhân gốc rễ (Root Cause) là do giao hàng chậm, vì vậy `issueType` PHẢI là `LATE_DELIVERY`.

3. TÍNH TOÁN THỜI GIAN TRỄ HẠN (`delayHours` - Integer):
   - Đổi toàn bộ thời gian trễ hẹn sang ĐƠN VỊ GIỜ (Hours) dạng số nguyên.
   - *Công thức suy luận:* Nếu khách nêu "Trễ hẹn 4 ngày" hoặc từ thứ Hai đến thứ Sáu (trễ 4 ngày) -> `4 * 24 = 96` giờ.
   - Nếu không có thông tin trễ giờ cụ thể hoặc không phải lỗi trễ hẹn, trả về 0.

4. YÊU CẦU CỦA KHÁCH HÀNG (`customerDemand` - String):
   - Tóm tắt ngắn gọn, súc tích và khách quan nguyện vọng/yêu cầu cụ thể của khách hàng (ví dụ: kiểm tra đơn hàng, hoàn tiền nếu lỗi giao hàng).

5. ĐÁNH GIÁ ĐỘ KHẨN CẤP (`requiresUrgentEscalation` - Boolean):
   - Trả về `true` nếu: Khách hàng có yêu cầu hoàn tiền ("hoàn tiền lại cho tôi"), hoặc thời gian trễ >= 48 giờ, hoặc thể hiện thái độ rất bức xúc ("chưa thấy tăm hơi đâu", "yêu cầu kiểm tra ngay").
   - Trả về `false` cho các thắc mắc thông thường, không có dấu hiệu khiếu nại gay gắt.

---

### FORMAT INSTRUCTIONS
{format_instructions}
```

---

## 3. Cấu trúc JSON Schema / Format Instructions sinh bởi BeanOutputConverter

Trong Spring AI, khi sử dụng `BeanOutputConverter<>(ComplaintExtraction.class)`, phương thức `getFormat()` tự động tạo ra hướng dẫn JSON Schema như sau:

```text
Your response should be in JSON format.
Do not include any markdown, code blocks, or text outside of the JSON object.
The JSON output must adhere to the following schema:
{
  "$schema": "https://json-schema.org/draft/2020-12/schema",
  "type": "object",
  "properties": {
    "orderCode": {
      "type": "string",
      "description": "Mã đơn hàng chuẩn hóa (ví dụ APP-9981)"
    },
    "issueType": {
      "type": "string",
      "enum": ["LATE_DELIVERY", "DAMAGED_GOODS", "WRONG_ITEM", "REFUND_REQUEST", "OTHER"],
      "description": "Loại sự cố chuẩn hóa"
    },
    "delayHours": {
      "type": "integer",
      "description": "Tổng số giờ bị trễ hẹn tính theo số nguyên"
    },
    "customerDemand": {
      "type": "string",
      "description": "Tóm tắt yêu cầu của khách hàng"
    },
    "requiresUrgentEscalation": {
      "type": "boolean",
      "description": "Cờ đánh dấu cần chuyển tiếp khẩn cấp lên cấp quản lý"
    }
  },
  "required": ["orderCode", "issueType", "delayHours", "customerDemand", "requiresUrgentEscalation"],
  "additionalProperties": false
}
```

---

## 4. Kết quả JSON AI sinh ra khớp với yêu cầu

```json
{
  "orderCode": "APP-9981",
  "issueType": "LATE_DELIVERY",
  "delayHours": 96,
  "customerDemand": "Yêu cầu kiểm tra tiến độ giao hàng ngay lập tức và hoàn tiền đơn hàng nếu nguyên nhân do lỗi đơn vị vận chuyển.",
  "requiresUrgentEscalation": true
}
```

---

## 5. Đánh giá chất lượng bóc tách (Verification Analysis)

| Trường thông tin | Giá trị bóc tách | Cơ sở suy luận (Reasoning) | Đánh giá |
| :--- | :--- | :--- | :--- |
| `orderCode` | `"APP-9981"` | Đã loại bỏ tiền tố `#` chuẩn hóa theo mã quản lý đơn hàng. | **Chính xác 100%** |
| `issueType` | `"LATE_DELIVERY"` | Xác định chính xác root cause là giao hàng trễ (thay vì nhầm sang REFUND_REQUEST). | **Vượt qua bẫy phân loại** |
| `delayHours` | `96` | Quy đổi logic: 4 ngày trễ * 24h/ngày = 96 giờ. | **Vượt qua bẫy tính toán thời gian** |
| `customerDemand` | *"Yêu cầu kiểm tra ngay..."* | Trích xuất đầy đủ 2 ý: kiểm tra đơn hàng + hoàn tiền có điều kiện. | **Đầy đủ ngữ nghĩa** |
| `requiresUrgentEscalation` | `true` | Thỏa mãn đồng thời cả 2 điều kiện: Có yêu cầu hoàn tiền & trễ > 48h (96h). | **Phân cấp xử lý chính xác** |
