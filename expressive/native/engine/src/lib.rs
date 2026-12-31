mod omnibox;
use adblock::{request::Request, Engine};
use std::{slice, str, sync::OnceLock};

// Renderers normally use one combination. Keep exceptions and blocks in a single engine.
static ENGINES: [OnceLock<Option<Engine>>; 3] = [const { OnceLock::new() }; 3];
const SNAPSHOTS: [&[u8]; 3] = [
    include_bytes!(concat!(env!("OUT_DIR"), "/network-1.bin")),
    include_bytes!(concat!(env!("OUT_DIR"), "/network-2.bin")),
    include_bytes!(concat!(env!("OUT_DIR"), "/network-3.bin")),
];

static IMPORTED: OnceLock<Engine> = OnceLock::new();

fn imported(text: &str) -> Engine {
    use adblock::lists::{FilterSet, ParseOptions, RuleTypes};
    let mut list = FilterSet::new(false);
    let mut options = ParseOptions::default();
    options.rule_types = RuleTypes::NetworkOnly;
    list.add_filter_list(text.to_owned(), options);
    Engine::new_with_filter_set(list)
}

const MAX_DAT: usize = 16 << 20;

// Only app-generated, private, immutable DAT files may enter this path.
// The renderer pins both file mappings for the lifetime of the process.
unsafe fn restore(dat: &'static [u8], text: &str) -> Engine {
    if !dat.is_empty() && dat.len() <= MAX_DAT {
        let mut engine = Engine::default();
        if engine.deserialize_from_owner(dat).is_ok() {
            return engine;
        }
    }
    imported(text)
}

#[cfg(unix)]
#[no_mangle]
/// # Safety
/// Caller owns a writable, freshly truncated private descriptor for the whole call.
pub unsafe extern "C" fn dromite_compile(input: Bytes, fd: i32) -> bool {
    use std::{fs::File, io::Write, os::fd::BorrowedFd};
    if input.len == 0 || input.len > 1 << 20 || fd < 0 {
        return false;
    }
    let Some(text) = input.text() else {
        return false;
    };
    let bytes = imported(text).serialize();
    if bytes.len() > MAX_DAT {
        return false;
    }
    let Ok(owned) = BorrowedFd::borrow_raw(fd).try_clone_to_owned() else {
        return false;
    };
    let mut file = File::from(owned);
    file.write_all(&bytes).is_ok() && file.sync_all().is_ok()
}

fn decide(
    mask: u32,
    custom: Option<&Engine>,
    url: &str,
    source: &str,
    kind: &str,
    method: &str,
) -> bool {
    if mask == 0 {
        return false;
    }
    let Ok(req) = Request::new(url, source, kind, method) else {
        return false;
    };
    let extra = custom.filter(|_| mask & 4 != 0);
    let bits = mask & 3;
    if bits == 0 {
        return extra.is_some_and(|e| e.check_network_request(&req).should_block());
    }
    let index = (bits - 1) as usize;
    let Some(engine) = ENGINES[index].get_or_init(|| {
        let mut engine = Engine::default();
        engine.deserialize(SNAPSHOTS[index]).ok()?;
        Some(engine)
    }) else {
        return false;
    };
    let Some(user) = extra else {
        return engine.check_network_request(&req).should_block();
    };
    let builtin = engine.check_network_request_subset(&req, false, true);
    if builtin.important {
        return true;
    }
    let local = user.check_network_request_subset(&req, false, true);
    local.important
        || (builtin.exception.is_none()
            && local.exception.is_none()
            && (builtin.should_block() || local.should_block()))
}

#[repr(C)]
pub struct Bytes {
    data: *const u8,
    len: usize,
}
impl Bytes {
    unsafe fn text(&self) -> Option<&str> {
        if self.data.is_null() || self.len > 2 * 1024 * 1024 {
            return None;
        }
        str::from_utf8(slice::from_raw_parts(self.data, self.len)).ok()
    }
}

/// # Safety
/// Inputs are immutable during this call. The private cache mapping must stay immutable and mapped until process exit.
#[no_mangle]
pub unsafe extern "C" fn crlabs_should_block(
    url: Bytes,
    source: Bytes,
    kind: Bytes,
    method: Bytes,
    mask: u32,
    rules: Bytes,
    cache: Bytes,
) -> bool {
    let custom = if mask & 4 != 0 && rules.len > 0 && rules.len <= 1024 * 1024 {
        IMPORTED.get().or_else(|| {
            rules.text().map(|text| {
                IMPORTED.get_or_init(|| {
                    let dat = if !cache.data.is_null() && cache.len <= MAX_DAT {
                        slice::from_raw_parts(cache.data, cache.len)
                    } else {
                        &[]
                    };
                    restore(dat, text)
                })
            })
        })
    } else {
        None
    };
    match (url.text(), source.text(), kind.text(), method.text()) {
        (Some(u), Some(s), Some(k), Some(m)) => decide(mask, custom, u, s, k, m),
        _ => false,
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    fn blocked(mask: u32, url: &str, source: &str, kind: &str, method: &str) -> bool {
        decide(mask, None, url, source, kind, method)
    }
    #[cfg(unix)]
    #[test]
    fn compile_descriptor() {
        use std::{fs, os::fd::AsRawFd};
        let file = std::env::temp_dir().join(format!("dromite-test-{}.dat", std::process::id()));
        let fd = fs::File::create_new(&file).unwrap();
        let text = b"||example.org^\n";
        assert!(unsafe {
            dromite_compile(
                Bytes {
                    data: text.as_ptr(),
                    len: text.len(),
                },
                fd.as_raw_fd(),
            )
        });
        assert!(fd.metadata().unwrap().len() > 0);
        let dat = fs::read(&file).unwrap();
        fs::remove_file(file).unwrap();
        let mut engine = Engine::default();
        engine.deserialize(&dat).unwrap();
        assert!(decide(
            4,
            Some(&engine),
            "https://example.org/a",
            "https://a.org",
            "script",
            "GET"
        ));
    }
    #[test]
    fn cache_round_trip() {
        let text = "||test.invalid^\n@@||test.invalid/pass";
        let dat = imported(text).serialize();
        for buf in [dat.clone(), dat[..10].to_vec(), vec![], {
            let mut b = dat.clone();
            *b.last_mut().unwrap() ^= 1;
            b
        }] {
            let from_cache = buf == dat;
            let e = unsafe { restore(buf.leak(), if from_cache { "" } else { text }) };
            for (p, want) in [("block", true), ("pass", false)] {
                assert_eq!(
                    decide(
                        4,
                        Some(&e),
                        &format!("https://test.invalid/{p}"),
                        "https://a.org",
                        "script",
                        "GET"
                    ),
                    want
                );
            }
        }
    }
    #[test]
    #[ignore]
    fn benchmark_load() {
        let text = (0..10000)
            .map(|i| format!("||ads{i}.invalid^\n"))
            .collect::<String>();
        let dat: &'static [u8] = imported(&text).serialize().leak();
        for cache in [&[][..], dat] {
            let start = std::time::Instant::now();
            for _ in 0..10 {
                std::hint::black_box(unsafe { restore(cache, &text) });
            }
            println!("{} bytes, avg {:?}", cache.len(), start.elapsed() / 10);
        }
    }
    #[test]
    fn user_rules_and_exceptions() {
        let own = imported("||sample.invalid^$script\n@@||serverads.net^");
        let check = |m, u, t| decide(m, Some(&own), u, "https://example.org", t, "GET");
        assert!(check(4, "https://sample.invalid/t.js", "script"));
        assert!(!check(7, "https://sample.invalid/t.js", "image"));
        assert!(!check(3, "https://sample.invalid/t.js", "script"));
        assert!(!check(7, "https://serverads.net/t.js", "script"));
        assert!(check(3, "https://serverads.net/t.js", "script"));
        assert!(!check(0, "https://sample.invalid/t.js", "script"));
    }
    #[test]
    fn compiled_rules() {
        let check = |url| blocked(3, url, "https://example.org/", "script", "GET");
        assert!(check("https://serverads.net/a.js"));
        assert!(check("https://cdn.serverads.net/a.js"));
        assert!(!check("https://notserverads.net/a.js"));
        assert!(!check("https://example.org/ok.js"));
        assert!(!check("invalid"));
    }

    #[test]
    fn path_type_and_party() {
        let path = "https://addthis.com/a/addthis_widget.js";
        assert!(blocked(3, path, "https://example.org", "script", "GET"));
        assert!(!blocked(3, path, "https://example.org", "image", "GET"));
        let stats = "https://api.tumblr.com/a/share/stats";
        assert!(blocked(3, stats, "https://example.org", "script", "GET"));
        assert!(!blocked(
            3,
            stats,
            "https://www.tumblr.com",
            "script",
            "GET"
        ));
    }
    #[test]
    fn ffi_rejects_bad_inputs() {
        let empty = || Bytes {
            data: std::ptr::null(),
            len: 1,
        };
        assert!(!unsafe {
            crlabs_should_block(empty(), empty(), empty(), empty(), 3, empty(), empty())
        });
    }

    #[test]
    fn independent_selections() {
        for mask in 0..=3 {
            for (url, bit) in [
                ("https://indiatimes.com/detector", 1),
                ("https://serverads.net/a.js", 2),
            ] {
                assert_eq!(
                    blocked(mask, url, "https://example.org", "script", "GET"),
                    mask & bit != 0,
                    "mask={mask} {url}"
                );
            }
        }
    }
}
