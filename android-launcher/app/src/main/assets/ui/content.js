window.AZUR_CONTENT = {
  "paymentMethods": [],
  "sections": [
    {
      "title": "Bước 1 · Chuẩn bị game & dữ liệu",
      "subtitle": "Làm đúng bước này để tránh lỗi thiếu tệp tài nguyên (E-GAME-INCOMPLETE).",
      "steps": [
        {
          "title": "Cài Azur Promilia bản Nhật (JP) ở bộ nhớ chính",
          "detail": "Bản Việt hoá hỗ trợ Azur Promilia bản JP (com.Yostar.AzurpromiliaJP) trên Android 11 trở lên. Không cài game trong Không gian thứ 2 / Dual App / máy ảo vì Local ADB chỉ đọc đúng dữ liệu của người dùng chính."
        },
        {
          "title": "Mở game tải xong dữ liệu vào màn hình chính",
          "detail": "Vào game ít nhất 1 lần cho game tải xong gói dữ liệu vào tới màn hình chính rồi vuốt thoát hẳn game khỏi đa nhiệm. Nếu bạn chọn gói tải Cơ bản (Basic ~6.5 GB) thay vì gói Đầy đủ (Full ~22 GB), chỉ cần giữ Wi-Fi có Internet khi bấm Cài Việt hoá — launcher sẽ tự tải bổ sung ~20 MB tệp mở rộng còn thiếu trực tiếp từ máy chủ Yostar."
        },
        {
          "title": "Chừa trống ít nhất 2–3 GB bộ nhớ máy",
          "detail": "Trước khi cài, ứng dụng luôn sao lưu tệp gốc an toàn và đối chiếu SHA-256 nên cần dư khoảng 2–3 GB dung lượng trống trong bộ nhớ trong."
        }
      ]
    },
    {
      "title": "Bước 2 · Kết nối Local ADB (chỉ ghép đôi 1 lần)",
      "subtitle": "Cần bật Wi-Fi và Gỡ lỗi không dây; từ lần sau chỉ bấm Kết nối nhanh 1 chạm.",
      "steps": [
        {
          "title": "Bật Wi-Fi và Tuỳ chọn nhà phát triển",
          "detail": "Gỡ lỗi không dây bắt buộc phải đang kết nối Wi-Fi (không bật được khi chỉ dùng 4G/5G). Vào Cài đặt → Thông tin điện thoại → chạm 7 lần vào 'Số bản dựng' (Xiaomi: 'Phiên bản OS / HyperOS / MIUI'; Samsung: vào mục Thông tin phần mềm → 'Số hiệu bản tạo')."
        },
        {
          "title": "Lưu ý bắt buộc theo từng hãng máy",
          "detail": "• OPPO / Realme / OnePlus: cuộn xuống cuối Tuỳ chọn nhà phát triển, BẬT 'Tắt giám sát quyền' (Disable permission monitoring), rồi tắt–bật lại Gỡ lỗi không dây.\n• Xiaomi / Redmi / POCO: bật thêm 'Gỡ lỗi USB (Cài đặt bảo mật)', cấp quyền Thông báo nổi và đặt Pin 'Không hạn chế'.\n• Samsung Galaxy (One UI 6+): nếu nút Gỡ lỗi không dây bị mờ, vào Bảo mật & quyền riêng tư → tạm tắt 'Trình tự động chặn' (Auto Blocker).\n• nubia / RedMagic, Vivo / iQOO, Huawei: đặt Pin của launcher thành 'Không hạn chế' để tránh bị ngắt Local ADB khi ẩn app."
        },
        {
          "title": "Ghép đôi bằng mã 6 số qua thanh thông báo",
          "detail": "Mở tab Local ADB → bấm 'Ghép đôi qua thông báo' (cấp quyền Thông báo nếu được hỏi) → trong trang Gỡ lỗi không dây bấm 'Ghép nối thiết bị bằng mã ghép nối'. GIỮ NGUYÊN cửa sổ hiện mã 6 số đó, kéo thanh thông báo từ mép trên xuống nhập đúng 6 chữ số rồi bấm Gửi."
        },
        {
          "title": "Nếu không thấy thông báo: dùng Nhập cổng thủ công",
          "detail": "Bật Chia đôi màn hình (nửa trên là Gỡ lỗi không dây, nửa dưới là Launcher) → mở mục 'Nhập cổng thủ công' trong tab Local ADB. Lưu ý: Cổng ghép là 5 số ngay dưới mã 6 số (khác với Cổng kết nối ở màn hình Gỡ lỗi không dây bên ngoài)."
        }
      ]
    },
    {
      "title": "Bước 3 · Cài Việt hoá & Tạo lối tắt an toàn",
      "subtitle": "Tự sao lưu bản gốc, tự tắt Gỡ lỗi không dây sau khi xong.",
      "steps": [
        {
          "title": "Kiểm tra game đã sẵn sàng ở trang Tổng quan",
          "detail": "Sau khi ghép đôi thành công, ứng dụng tự kết nối và đọc phiên bản game. Đảm bảo Azur Promilia đã vuốt thoát hẳn khỏi danh sách ứng dụng gần đây."
        },
        {
          "title": "Bấm Cài Việt hoá và giữ màn hình sáng",
          "detail": "Chạm nút 'Cài Việt hoá ngay' và chờ khoảng 20–40 giây đến 100%. Nếu máy đang dùng gói Basic, hãy giữ Wi-Fi ổn định để launcher tự tải bổ sung vài tệp mở rộng. Cài xong app tự tắt Gỡ lỗi không dây giúp bạn mở VNeID và app Ngân hàng bình thường."
        },
        {
          "title": "Tạo lối tắt Azur VH ngoài màn hình chính",
          "detail": "Chạm 'Lối tắt Azur VH' ở trang Tổng quan để ghim nút vào game ngoài màn hình chính. Hằng ngày bạn mở game qua nút này (không cần bật ADB) để được nhắc trước nếu game sắp có bản cập nhật lớn."
        }
      ]
    },
    {
      "title": "Bước 4 · Cập nhật, Về bản gốc & Sửa lỗi thường gặp",
      "subtitle": "Cập nhật trực tiếp trong app và gỡ sạch về tiếng Nhật gốc chỉ với 1 chạm.",
      "steps": [
        {
          "title": "Cập nhật bản dịch hoặc Launcher ngay trong ứng dụng",
          "detail": "Khi có bản Việt hoá mới, bấm 'Tải bản mới' ở Tổng quan rồi bấm 'Cập nhật Việt hoá'. Khi có bản Launcher APK mới, vào Cài đặt → 'Kiểm tra app' để tải và cài đè ngay trong app mà không mất dữ liệu hay khoá ghép đôi."
        },
        {
          "title": "Đưa game về bản gốc trước khi cập nhật lớn",
          "detail": "Bật Wi-Fi + Gỡ lỗi không dây → bấm 'Kết nối nhanh' (không cần mã 6 số) → mở Công cụ khác → bấm 'Về bản gốc'. Nếu từng cài dở bị ngắt giữa chừng, chỉ cần bấm thanh cảnh báo vàng 'Khôi phục lại lần cài bị gián đoạn'."
        },
        {
          "title": "Cách xử lý nhanh các mã lỗi phổ biến",
          "detail": "• E-GAME-INCOMPLETE (Thiếu dữ liệu tài nguyên): Mở game tải xong vào màn hình chính rồi thoát hẳn, hoặc giữ Wi-Fi có mạng bấm Cài lại để app tự tải bổ sung tệp gói Full còn thiếu.\n• E-ADB-PERM (Bị chặn quyền): Kiểm tra nút 'Tắt giám sát quyền' (OPPO/Realme/OnePlus) hoặc 'Gỡ lỗi USB (Cài đặt bảo mật)' (Xiaomi).\n• E-ADB-CONN-REFUSED / E-ADB-NO-WIFI: Bật Wi-Fi, tắt rồi bật lại Gỡ lỗi không dây và bấm Kết nối nhanh.\n• E-ADB-PAIR: Đóng/mở lại hộp mã 6 số mới, giữ nguyên màn hình mã khi nhập.\n• E-STORAGE: Giải phóng thêm 2–3 GB bộ nhớ trong rồi cài lại.\n• Nếu vẫn lỗi: bấm 'Sao chép báo lỗi' trong hộp thoại lỗi và gửi cho nhóm phát triển."
        }
      ]
    }
  ],
  "faq": [
    {
      "question": "Báo lỗi thiếu tệp tài nguyên (E-GAME-INCOMPLETE) hoặc lỗi No such file or directory là gì?",
      "answer": "Do game Azur Promilia trên máy chưa tải xong dữ liệu vào màn hình chính, hoặc bạn chọn gói tải Cơ bản (Basic ~6.5 GB) nên chưa có sẵn một vài gói giao diện mở rộng thuộc gói Đầy đủ (Full ~22 GB). Từ bản Launcher v1.1.1.8 trở đi, chỉ cần giữ Wi-Fi có Internet rồi bấm Cài Việt hoá lại — app sẽ tự tải bổ sung đúng ~20 MB tệp gốc còn thiếu từ máy chủ Yostar và cài hoàn tất. Nếu muốn cài hoàn toàn offline, hãy tải đủ gói Full trong game trước."
    },
    {
      "question": "Chơi game hằng ngày có cần bật Local ADB hoặc Wi-Fi không?",
      "answer": "Không cần! Local ADB và Wi-Fi chỉ dùng tạm 1–2 phút đúng lúc cài, cập nhật hoặc gỡ Việt hoá. Cài xong app tự tắt Gỡ lỗi không dây, bạn mở game bằng nút 'Azur VH' và chơi bằng 4G/5G hoàn toàn bình thường."
    },
    {
      "question": "Cài xong có dùng VNeID và ứng dụng Ngân hàng bình thường không?",
      "answer": "Có. App mặc định bật tính năng 'Tự tắt Gỡ lỗi không dây sau khi cài'. Nếu app ngân hàng của bạn vẫn yêu cầu tắt luôn Tuỳ chọn nhà phát triển, hãy chạm nút 'Nhà phát triển' ở màn hình hoàn tất để gạt tắt nhanh (khoá ghép đôi vẫn được giữ lại)."
    },
    {
      "question": "Vì sao máy OPPO / Realme / OnePlus / Xiaomi nối được ADB nhưng bị chặn quyền (E-ADB-PERM)?",
      "answer": "ROM các hãng này mặc định chặn shell ghi vào Android/data. OPPO / Realme / OnePlus: cuộn xuống cuối Tuỳ chọn nhà phát triển và BẬT 'Tắt giám sát quyền'. Xiaomi / Redmi / POCO: bật thêm 'Gỡ lỗi USB (Cài đặt bảo mật)'. Xong tắt rồi bật lại Gỡ lỗi không dây và bấm Kết nối nhanh."
    },
    {
      "question": "Trên máy Samsung nút Gỡ lỗi không dây bị làm mờ không gạt được?",
      "answer": "Trên Samsung One UI 6 trở lên, tính năng bảo vệ 'Trình tự động chặn' (Auto Blocker) khoá Gỡ lỗi không dây. Bạn vào Cài đặt → Bảo mật và quyền riêng tư → Trình tự động chặn để tắt tạm trong lúc cài Việt hoá, cài xong có thể bật lại bình thường."
    },
    {
      "question": "Vì sao máy nubia / RedMagic / Vivo / Xiaomi hay bị ngắt Local ADB giữa chừng?",
      "answer": "Trình tối ưu pin của máy tự đóng dịch vụ nền khi chuyển sang màn hình Cài đặt hoặc khi tắt màn hình. Hãy bấm 'Bỏ hạn chế pin' trong mục Cài đặt của launcher (chọn Không hạn chế / Unrestricted) và giữ màn hình sáng trong suốt 20–40 giây lúc cài."
    },
    {
      "question": "Không thấy thông báo nhập mã 6 số hoặc báo hết 60 giây dò cổng?",
      "answer": "1) Kiểm tra đã cấp quyền Thông báo cho app chưa (Xiaomi bật thêm Thông báo nổi).\n2) Mở đúng cửa sổ 'Ghép nối thiết bị bằng mã ghép nối' và giữ nguyên cửa sổ đó.\n3) Nếu mạng Wi-Fi chặn dò mDNS tự động, dùng Chia đôi màn hình và nhập trực tiếp Cổng ghép + Mã 6 số ở mục 'Nhập cổng thủ công' trong tab Local ADB."
    },
    {
      "question": "Đã ghép đôi 1 lần rồi, lần sau có phải nhập lại mã 6 số không?",
      "answer": "Không cần! Khoá ghép đôi được lưu vĩnh viễn trên máy bạn (trừ khi bạn gỡ app hoặc bấm Thu hồi uỷ quyền gỡ lỗi). Lần sau chỉ cần bật Wi-Fi + Gỡ lỗi không dây rồi bấm 'Kết nối nhanh' 1 chạm."
    },
    {
      "question": "Khi có bản Việt hoá mới hoặc bản Launcher mới có cần gỡ app tải lại không?",
      "answer": "Không cần gỡ! Bạn bấm 'Tải bản mới' để cập nhật dữ liệu Việt hoá, hoặc vào Cài đặt → 'Kiểm tra app' để tải và cài đè bản Launcher APK mới trực tiếp ngay trong ứng dụng."
    },
    {
      "question": "Vì sao app báo không thấy game hoặc sai phiên bản?",
      "answer": "Bản Việt hoá hiện chỉ hỗ trợ Azur Promilia bản Nhật (JP · com.Yostar.AzurpromiliaJP). Nếu game trên máy vừa cập nhật phiên bản tài nguyên mới hơn gói dịch, hãy đưa game về bản gốc (nếu đang cài VH) và chờ nhóm dịch cập nhật gói tương thích."
    },
    {
      "question": "Cài Việt hoá có an toàn cho tài khoản game và thiết bị không?",
      "answer": "Launcher chỉ thao tác đúng thư mục dữ liệu của Azur Promilia JP, xác minh SHA-256 2 chiều cho mọi tệp, luôn sao lưu bản gốc và đính kèm mã nguồn công khai ngay trong APK để bạn kiểm chứng. Tuy nhiên vì đây là bản Việt hoá cộng đồng không chính thức, bạn nên luôn bấm 'Về bản gốc' trước mỗi đợt cập nhật game lớn."
    }
  ]
};
