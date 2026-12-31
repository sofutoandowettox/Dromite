use adblock::{
    lists::{FilterSet, ParseOptions, RuleTypes},
    Engine,
};
use std::{env, fs, path::PathBuf};
fn main() {
    for mask in 1..=3 {
        let mut set = FilterSet::new(false);
        for (bit, name) in [(1, "filters"), (2, "privacy")] {
            if mask & bit == 0 {
                continue;
            }
            let path = format!("lists/{name}.txt");
            println!("cargo:rerun-if-changed={path}");
            let mut depth = 0;
            let mut rules = Vec::new();
            let data = fs::read_to_string(path).unwrap();
            for line in data.lines().map(str::trim) {
                if line.starts_with("!#if ") {
                    depth += 1;
                }
                if line.starts_with("!#endif") {
                    assert!(depth > 0);
                    depth -= 1;
                }
                if depth == 0 && !line.is_empty() && !line.starts_with('!') {
                    rules.push(line);
                }
            }
            assert_eq!(depth, 0);
            let mut opts = ParseOptions::default();
            opts.rule_types = RuleTypes::NetworkOnly;
            set.add_filter_list(rules.join("\n"), opts);
        }
        let engine = Engine::new_with_filter_set(set);
        fs::write(
            PathBuf::from(env::var_os("OUT_DIR").unwrap()).join(format!("network-{mask}.bin")),
            engine.serialize(),
        )
        .unwrap();
    }
}
