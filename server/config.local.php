<?php
// Chỉ dùng khi chạy thử trên máy. KHÔNG upload file này lên hosting.
return [
    'host'    => '127.0.0.1',
    'dbname'  => 'textnoi',
    'user'    => 'root',
    'pass'    => '',
    // Rỗng = API không kiểm tra khoá, dùng cho test local trên emulator.
    'api_key' => '',
];
