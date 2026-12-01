<?php
// API đồng bộ danh sách nội dung chữ nổi.
// GET  api.php?key=KHOÁ              → {"ok":true,"items":["...","..."]}
// POST api.php?key=KHOÁ  body {"items":["...","..."]} → thay toàn bộ danh sách
require __DIR__ . '/config.php';

header('Content-Type: application/json; charset=utf-8');

// api_key rỗng = không bắt buộc khoá (chỉ dùng khi chạy local).
if ((string) $CONFIG['api_key'] !== ''
        && !hash_equals((string) $CONFIG['api_key'], (string) ($_GET['key'] ?? ''))) {
    http_response_code(403);
    echo json_encode(['ok' => false, 'error' => 'Sai khoá truy cập'], JSON_UNESCAPED_UNICODE);
    exit;
}

$pdo = null;
try {
    $dsn = 'mysql:host=' . $CONFIG['host'] . ';dbname=' . $CONFIG['dbname'] . ';charset=utf8mb4';
    $pdo = new PDO($dsn, $CONFIG['user'], $CONFIG['pass'], [
        PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
        PDO::ATTR_TIMEOUT => 10,
    ]);

    $method = $_SERVER['REQUEST_METHOD'] ?? 'GET';

    if ($method === 'GET') {
        $rows = $pdo->query('SELECT content FROM text_contents ORDER BY sort_order, id')
            ->fetchAll(PDO::FETCH_COLUMN);
        echo json_encode(['ok' => true, 'items' => $rows], JSON_UNESCAPED_UNICODE);
        exit;
    }

    if ($method === 'POST') {
        $body = json_decode(file_get_contents('php://input'), true);
        $items = $body['items'] ?? null;
        if (!is_array($items)) {
            throw new InvalidArgumentException('Thiếu danh sách items');
        }
        if (count($items) > 100) {
            throw new InvalidArgumentException('Tối đa 100 nội dung');
        }

        $pdo->beginTransaction();
        $pdo->exec('DELETE FROM text_contents');
        $stmt = $pdo->prepare('INSERT INTO text_contents (content, sort_order) VALUES (?, ?)');
        $index = 0;
        foreach ($items as $text) {
            $stmt->execute([mb_substr((string) $text, 0, 5000), $index]);
            $index++;
        }
        $pdo->commit();

        echo json_encode(['ok' => true, 'saved' => $index], JSON_UNESCAPED_UNICODE);
        exit;
    }

    http_response_code(405);
    echo json_encode(['ok' => false, 'error' => 'Phương thức không hỗ trợ'], JSON_UNESCAPED_UNICODE);
} catch (Throwable $e) {
    if ($pdo instanceof PDO && $pdo->inTransaction()) {
        $pdo->rollBack();
    }
    http_response_code(500);
    echo json_encode(['ok' => false, 'error' => $e->getMessage()], JSON_UNESCAPED_UNICODE);
}
