<?php
// Cấu hình máy chủ MySQL.
// Sửa DB_NAME thành tên database bạn tạo trong panel.
$CONFIG = [
    'host'    => 'sql211.infinityfree.com',
    'dbname'  => 'if0_41913855_vdbao',
    'user'    => 'if0_41913855',
    'pass'    => 'uOIEU6doTw',
    // Rỗng = không kiểm tra khoá: ai biết URL cũng đọc/ghi được danh sách.
    'api_key' => '',
];

// Khi chạy thử trên máy local: tạo config.local.php (không upload lên hosting).
if (is_file(__DIR__ . '/config.local.php')) {
    $CONFIG = array_merge($CONFIG, require __DIR__ . '/config.local.php');
}
