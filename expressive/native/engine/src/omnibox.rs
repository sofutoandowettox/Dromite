// Chromium passes already-normalized UTF-16. Offsets must remain code units,
// including overlapping matches and the end position for an empty query.
fn offsets(s: &[u16], q: &[u16], out: &mut [u16]) -> usize {
    if q.len() > s.len() {
        return 0;
    }
    let end = s.len() - q.len() + 1;
    if q.is_empty() {
        for (i, p) in out[..end].iter_mut().enumerate() {
            *p = i as u16;
        }
        return end;
    }
    let mut n = 0;
    let mut i = 0;
    let last = q.len() - 1;
    let mut record = |j: usize| {
        if q.len() <= 2 || s[j + 1..j + last] == q[1..last] {
            out[n] = j as u16;
            n += 1;
        }
    };
    // Eight candidate starts per pass. The last lane's final character is
    // inside s because i+8 <= end. No padded reads or UTF-8 conversion.
    while i + 8 <= end {
        let a = &s[i..i + 8];
        let b = &s[i + last..i + last + 8];
        let lane = |k: usize| ((a[k] == q[0]) & (b[k] == q[last])) as u16;
        // Explicit reduction keeps the loop vectorizable under opt-level=s.
        let mut mask = lane(0)
            | lane(1) << 1
            | lane(2) << 2
            | lane(3) << 3
            | lane(4) << 4
            | lane(5) << 5
            | lane(6) << 6
            | lane(7) << 7;
        while mask != 0 {
            record(i + mask.trailing_zeros() as usize);
            mask &= mask - 1;
        }
        i += 8;
    }
    for j in i..end {
        if s[j] == q[0] && s[j + last] == q[last] {
            record(j);
        }
    }
    n
}

/// # Safety
/// Caller supplies two valid UTF-16 spans and a disjoint 2049-slot output buffer.
#[no_mangle]
pub unsafe extern "C" fn dromite_offsets(
    s: *const u16,
    len: usize,
    q: *const u16,
    qlen: usize,
    out: *mut u16,
) -> usize {
    if len > 2048 || qlen > len || s.is_null() || q.is_null() || out.is_null() {
        return 0;
    }
    offsets(
        std::slice::from_raw_parts(s, len),
        std::slice::from_raw_parts(q, qlen),
        std::slice::from_raw_parts_mut(out, 2049),
    )
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn exact_matches() {
        let mut out = [0; 2049];
        for len in (0..96).chain([2047, 2048]) {
            for base in ["aaaaa", "ababa", "Москва 🐍", "https://sub.domain/path?"] {
                let s: Vec<u16> = base
                    .encode_utf16()
                    .collect::<Vec<_>>()
                    .into_iter()
                    .cycle()
                    .take(len)
                    .collect();
                for q in [
                    "",
                    "a",
                    "aa",
                    "aba",
                    "Мос",
                    "🐍",
                    "а",
                    "path",
                    "not found",
                    "aaaacaaaa",
                ] {
                    let needle: Vec<_> = q.encode_utf16().collect();
                    let n = unsafe {
                        dromite_offsets(
                            s.as_ptr(),
                            len,
                            needle.as_ptr(),
                            needle.len(),
                            out.as_mut_ptr(),
                        )
                    };
                    let want: Vec<_> = (0..=s.len())
                        .filter(|&j| s[j..].starts_with(&needle))
                        .map(|j| j as u16)
                        .collect();
                    assert_eq!(&out[..n], want);
                }
            }
        }
    }
}
