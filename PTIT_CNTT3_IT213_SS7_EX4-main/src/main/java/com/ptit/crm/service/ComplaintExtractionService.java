package com.ptit.crm.service;

import com.ptit.crm.dto.ComplaintExtraction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Service sử dụng Spring AI ChatModel kết hợp BeanOutputConverter
 * để bóc tách thông tin khiếu nại dạng văn bản tự do thành đối tượng Java Record.
 */
@Service
public class ComplaintExtractionService {

    private static final Logger log = LoggerFactory.getLogger(ComplaintExtractionService.class);

    private final ChatModel chatModel;
    private final BeanOutputConverter<ComplaintExtraction> outputConverter;

    private static final String EXTRACTION_PROMPT_TEMPLATE = """
        ### ROLE & GOAL (VAI TRÒ & NHIỆM VỤ)
        Bạn là một AI Data Extraction Engine chuyên biệt cho hệ thống CRM của Rikkei Retail.
        Nhiệm vụ của bạn là đọc hiểu đoạn khiếu nại dạng văn bản tự do của khách hàng, suy luận logic (Reasoning) để giải quyết các bẫy dữ liệu và bóc tách chính xác thành định dạng JSON có cấu trúc.

        ---

        ### INPUT TEXT (VĂN BẢN KHIẾU NẠI)
        \"\"\"
        {complaint_text}
        \"\"\"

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
           - Lưu ý: Mặc dù khách có nhắc đến hoàn tiền, nhưng nguyên nhân gốc rễ (Root Cause) là do giao hàng chậm, vì vậy `issueType` PHẢI là `LATE_DELIVERY`.

        3. TÍNH TOÁN THỜI GIAN TRỄ HẠN (`delayHours` - Integer):
           - Đổi toàn bộ thời gian trễ hẹn sang ĐƠN VỊ GIỜ (Hours) dạng số nguyên.
           - Công thức suy luận: Nếu khách nêu "Trễ hẹn 4 ngày" hoặc từ thứ Hai đến thứ Sáu (trễ 4 ngày) -> 4 * 24 = 96 giờ.
           - Nếu không có thông tin trễ giờ cụ thể hoặc không phải lỗi trễ hẹn, trả về 0.

        4. YÊU CẦU CỦA KHÁCH HÀNG (`customerDemand` - String):
           - Tóm tắt ngắn gọn, súc tích và khách quan nguyện vọng/yêu cầu cụ thể của khách hàng.

        5. ĐÁNH GIÁ ĐỘ KHẨN CẤP (`requiresUrgentEscalation` - Boolean):
           - Trả về true nếu: Khách hàng có yêu cầu hoàn tiền ("hoàn tiền lại cho tôi"), hoặc thời gian trễ >= 48 giờ, hoặc thể hiện thái độ rất bức xúc ("chưa thấy tăm hơi đâu", "yêu cầu kiểm tra ngay").
           - Trả về false cho các thắc mắc thông thường, không có dấu hiệu khiếu nại gay gắt.

        ---

        ### FORMAT INSTRUCTIONS
        {format_instructions}
        """;

    @Autowired
    public ComplaintExtractionService(ChatModel chatModel) {
        this.chatModel = chatModel;
        this.outputConverter = new BeanOutputConverter<>(ComplaintExtraction.class);
    }

    /**
     * Bóc tách thông tin khiếu nại tự do thành Java Record ComplaintExtraction.
     *
     * @param rawComplaintText Đoạn văn bản khiếu nại của khách hàng
     * @return Đối tượng ComplaintExtraction đã được chuẩn hóa
     */
    public ComplaintExtraction extractComplaint(String rawComplaintText) {
        log.info("Bắt đầu bóc tách dữ liệu khiếu nại: {}", rawComplaintText);

        PromptTemplate template = new PromptTemplate(EXTRACTION_PROMPT_TEMPLATE);
        Prompt prompt = template.create(Map.of(
                "complaint_text", rawComplaintText,
                "format_instructions", outputConverter.getFormat()
        ));

        String rawResponse = chatModel.call(prompt).getResult().getOutput().getContent();
        log.debug("LLM Raw Response: {}", rawResponse);

        ComplaintExtraction extractedData = outputConverter.convert(rawResponse);
        log.info("Bóc tách thành công dữ liệu: {}", extractedData);

        return extractedData;
    }
}
