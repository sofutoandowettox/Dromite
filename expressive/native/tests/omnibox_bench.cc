// Compare the previous Chromium MatchTermInString loop with the Rust ABI.
#include <array>
#include <cassert>
#include <chrono>
#include <iostream>
#include <string>
#include <vector>

extern "C" size_t dromite_offsets(const char16_t*, size_t, const char16_t*, size_t, uint16_t*);
using Matches = std::vector<std::array<size_t,3>>;
using Text = std::u16string;
Matches before(const Text& s, const Text& q) {
  const Text& t = s.length()>2048 ? s.substr(0,2048) : s;
  Matches m;
  for (auto i=t.find(q); i!=Text::npos; i=t.find(q,i+1)) m.push_back({1,i,q.size()});
  return m;
}
Matches after(const Text& s, const Text& q) {
  std::array<uint16_t,2049> offsets;
  size_t n=dromite_offsets(s.data(),std::min(s.size(),size_t(2048)),q.data(),q.size(),offsets.data());
  Matches m;
  m.reserve(n);
  for(size_t j=0;j<n;++j) m.push_back({1,offsets[j],q.size()});
  return m;
}
int main() {
  std::vector<Text> rows={u"https://github.com/brave/adblock-rust/issues/29",
    u"Москва и область | Яндекс Карты",u"Dromite",u"🐍 Новости · главная страница",
    u"https://www.example.org/articles/2026/12/123?q=test&hl=ru#top",
    u"https://docs.example.com/projects/search/autocomplete/android/chrome/arm64"};
  std::vector<Text> queries={u"com",u"e",u"Новости",u"🐍",u"об",u"https",u"x",u"a",u"ru",u"git"};
  for(auto& row:rows) for(auto& q:queries) assert(before(row,q)==after(row,q));
  for (auto f:{before,after,after,before}) {
    size_t hits=0;
    auto start=std::chrono::steady_clock::now();
    for(int i=0;i<20000;++i) for(auto& row:rows) for(auto& q:queries) hits+=f(row,q).size();
    auto us=std::chrono::duration_cast<std::chrono::microseconds>(std::chrono::steady_clock::now()-start).count();
    std::cout<<(f==before?"C++":"Rust")<<" "<<us<<" us, "<<hits<<" hits\n";
  }
}
