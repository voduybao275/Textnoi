// API đồng bộ Text Nổi — bản Cloudflare Workers + D1.
// GET  /?key=KHOÁ                          → {"ok":true,"items":["...","..."]}
// POST /?key=KHOÁ  body {"items":["..."]}  → thay toàn bộ danh sách chữ nổi
// GET  /vocab?key=KHOÁ                     → {"ok":true,"items":[{"word":"...","meaning":"..."}]}
// POST /vocab?key=KHOÁ body {"items":[{"word":"...","meaning":"..."}]} → thay toàn bộ từ vựng
// Thêm ?lesson=N vào /vocab (N = 0: từ vựng chung, 1–25: từ vựng của bài đó):
// GET chỉ lấy từ của bài đó, POST chỉ thay từ của bài đó. Không có lesson = cả bảng.
// Cần binding D1 tên DB; biến API_KEY rỗng/không đặt = không kiểm tra khoá.

const MAX_ITEMS = 100;
const MAX_LENGTH = 5000;
const MAX_WORD = 200;
const MAX_READING = 200;
const MAX_MEANING = 2000;

function json(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      'content-type': 'application/json; charset=utf-8',
      'access-control-allow-origin': '*',
    },
  });
}

// lesson: null = không lọc (cả bảng), 0 = từ vựng chung, 1–25 = từ vựng của bài đó.
function parseLesson(value) {
  if (value === null || value === '') return null;
  const n = parseInt(value, 10);
  if (Number.isNaN(n)) return null;
  return Math.max(0, Math.min(25, n));
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const key = env.API_KEY ?? '';
    if (key !== '' && key !== (url.searchParams.get('key') ?? '')) {
      return json({ ok: false, error: 'Sai khoá truy cập' }, 403);
    }
    const isVocab = url.pathname === '/vocab';

    try {
      if (request.method === 'GET') {
        if (isVocab) {
          const lesson = parseLesson(url.searchParams.get('lesson'));
          let query = 'SELECT word, reading, meaning FROM vocabulary';
          if (lesson !== null) query += ' WHERE lesson = ?';
          query += ' ORDER BY sort_order, id';
          const stmt = env.DB.prepare(query);
          const { results } = lesson === null
            ? await stmt.all()
            : await stmt.bind(lesson).all();
          return json({ ok: true, items: results.map((row) => ({ word: row.word, reading: row.reading ?? '', meaning: row.meaning })) });
        }
        const { results } = await env.DB
          .prepare('SELECT content FROM text_contents ORDER BY sort_order, id')
          .all();
        return json({ ok: true, items: results.map((row) => row.content) });
      }

      if (request.method === 'POST') {
        let body = null;
        try {
          body = await request.json();
        } catch (ignored) {
          // Body không phải JSON: rơi xuống báo lỗi thiếu items.
        }
        const items = body?.items;
        if (!Array.isArray(items)) {
          return json({ ok: false, error: 'Thiếu danh sách items' }, 400);
        }
        if (items.length > MAX_ITEMS) {
          return json({ ok: false, error: 'Tối đa 100 mục' }, 400);
        }

        if (isVocab) {
          const lesson = parseLesson(url.searchParams.get('lesson'));
          const statements = lesson === null
            ? [env.DB.prepare('DELETE FROM vocabulary')]
            : [env.DB.prepare('DELETE FROM vocabulary WHERE lesson = ?').bind(lesson)];
          items.forEach((entry, index) => {
            const word = String(entry?.word ?? '').slice(0, MAX_WORD);
            const reading = String(entry?.reading ?? '').slice(0, MAX_READING);
            const meaning = String(entry?.meaning ?? '').slice(0, MAX_MEANING);
            statements.push(
              env.DB.prepare('INSERT INTO vocabulary (word, reading, meaning, sort_order, lesson) VALUES (?, ?, ?, ?, ?)')
                .bind(word, reading, meaning, index, lesson ?? 0)
            );
          });
          await env.DB.batch(statements);
          return json({ ok: true, saved: items.length });
        }

        const statements = [env.DB.prepare('DELETE FROM text_contents')];
        items.forEach((text, index) => {
          statements.push(
            env.DB.prepare('INSERT INTO text_contents (content, sort_order) VALUES (?, ?)')
              .bind(String(text).slice(0, MAX_LENGTH), index)
          );
        });
        await env.DB.batch(statements);
        return json({ ok: true, saved: items.length });
      }

      return json({ ok: false, error: 'Phương thức không hỗ trợ' }, 405);
    } catch (error) {
      return json({ ok: false, error: String(error?.message ?? error) }, 500);
    }
  },
};
