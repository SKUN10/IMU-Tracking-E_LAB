📱 IMU Tracking Dataset Collector (V3.0 Stable)

Ứng dụng Android mã nguồn mở được thiết kế chuyên biệt cho các nhà nghiên cứu và kỹ sư AI/ML để thu thập dữ liệu cảm biến quán tính (IMU) liên tục. Phục vụ đắc lực cho bài toán Human Activity Recognition (HAR).

✨ Tính năng nổi bật

Zero-Order Hold (ZOH) Filter ở 50Hz: Hệ thống tự động downsample và đồng bộ hóa dữ liệu phần cứng với tần số cố định 50Hz (20ms/mẫu). Đảm bảo dữ liệu 9 trục (Acc, Gyro, Mag) không bao giờ bị null hay rớt nhịp.

Quản lý Đa hồ sơ (Multi-User & Multi-Activity): Phân loại dữ liệu rõ ràng ngay từ khâu thu thập. Hỗ trợ tạo nhiều người dùng (user_01, user_02) và 10 nhãn hoạt động (activity_01 -> activity_10).

Tự động Đánh số Lần thử (Auto-increment Trial): Thuật toán tự động quét bộ nhớ và cấp phát số Trial tiếp theo (VD: 001, 002), chống ghi đè dữ liệu.

Anti-Lag Architecture: Giao diện Jetpack Compose được thiết kế đặc biệt (State Machine Lock), không render dữ liệu cảm biến lên màn hình nhằm giữ mức sử dụng CPU < 25%, chống lag/crash ứng dụng khi đo đạc trong thời gian dài.

🏃 Danh mục Hoạt động (Activity Mapping & Demonstrations)

Để đảm bảo tính nhất quán trong quá trình thu thập dữ liệu từ nhiều người dùng khác nhau, toàn bộ các hoạt động (activity_XX) được định nghĩa và có video .mp4 mô phỏng chuẩn xác.

Các video mô phỏng được lưu trữ tại thư mục: /docs/reference_videos/
Đang cập nhật

📂 Cấu trúc Lưu trữ & Dữ liệu

1. Cấu trúc Source Code & Tài liệu (Trên GitHub)
```
/
├── app/                      # Source code Android Studio
├── docs/
│   └── reference_videos/     # THƯ MỤC CHỨA CÁC FILE .MP4 MÔ PHỎNG
│       ├── activity_01_demo.mp4
│       └── activity_02_demo.mp4
└── README.md
```

3. Cấu trúc Dữ liệu thu thập được (Trên Điện thoại)

Ứng dụng sử dụng Scoped Storage (Android 10+). Toàn bộ dữ liệu được tổ chức theo cấu trúc cây thư mục phân cấp theo User:
```
/Android/data/[package_name]/files/IMU_Data/
├── user_01/
│   ├── user_01_activity_01_trial_001.csv
│   └── user_01_activity_02_trial_001.csv
└── user_02/
    └── user_02_activity_01_trial_001.csv
```

📄 Định dạng file CSV (Dataset Ready)

File đầu ra được tối ưu hóa cho thư viện Pandas (Python), bao gồm Metadata và Dữ liệu 9 trục.

# Metadata
```
User: user_01
Activity: activity_01
SamplingRate: 50Hz
Timestamp_Start: 2026-05-23 10:00:00
# Data
Timestamp,Acc_X,Acc_Y,Acc_Z,Gyro_X,Gyro_Y,Gyro_Z,Mag_X,Mag_Y,Mag_Z
1621665600000,0.5234,9.8765,0.0567,0.0012,-0.0045,0.0089,-10.5678,5.4321,50.1234
1621665600020,0.5250,9.8780,0.0580,0.0010,-0.0050,0.0095,-10.5700,5.4300,50.1200
```

🚀 Hướng dẫn Sử dụng (Workflow)

Mở ứng dụng: Cấp quyền truy cập Cảm biến và Bộ nhớ.

Cấu hình Hồ sơ: * Chọn User từ Dropdown (hoặc tạo mới bằng nút +).

Chọn Activity cần thu thập (Hãy cho Subject xem video .mp4 tương ứng trước khi đo).

Bắt đầu: Nhấn nút ▶ BẮT ĐẦU. Giao diện sẽ khóa toàn bộ cấu hình để bảo vệ dữ liệu.

Thực hiện hành động: Người dùng thực hiện chuỗi chuyển động liên tục.

Kết thúc: Nhấn nút ✕ KẾT THÚC. Dữ liệu được Flush an toàn ra bộ nhớ máy và tự động tính toán số Trial cho lần đo tiếp theo.


🛠️ Công nghệ sử dụng (Tech Stack)

Ngôn ngữ: Kotlin

Giao diện: Jetpack Compose (Single-screen layout)

Bất đồng bộ: Kotlin Coroutines & Dispatchers.IO (Xử lý ZOH Filter & File I/O)

Kiến trúc: MVVM (Model-View-ViewModel)


📋 Yêu cầu Cài đặt (Requirements)

Android Studio: Dolphin (2021.3.1) trở lên.

JDK: 11+

Min SDK: 29 (Android 10)

Target SDK: 33+ (Android 13+)

Phần cứng yêu cầu: Thiết bị có tích hợp Accelerometer, Gyroscope và Magnetometer (Đã test ổn định trên Samsung Galaxy A73 5G).

🤝 Đóng góp (Contributing)

Mọi đóng góp (Pull Requests, Issues báo lỗi, Ý tưởng tính năng mới) đều được hoan nghênh. Xin vui lòng tạo Issue trước khi submit Pull Request lớn.

📜 Giấy phép (License)

Dự án này được phân phối dưới giấy phép MIT License. Xem file LICENSE để biết thêm chi tiết.
