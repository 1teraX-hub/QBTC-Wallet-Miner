#include <jni.h>
#include <cstdint>
#include <cstring>
#include <string>
#include <sstream>
#include <iomanip>
#include <chrono>
#include <algorithm>
#include <vector>

static const uint32_t K[64] = {
0x428a2f98,0x71374491,0xb5c0fbcf,0xe9b5dba5,0x3956c25b,0x59f111f1,0x923f82a4,0xab1c5ed5,
0xd807aa98,0x12835b01,0x243185be,0x550c7dc3,0x72be5d74,0x80deb1fe,0x9bdc06a7,0xc19bf174,
0xe49b69c1,0xefbe4786,0x0fc19dc6,0x240ca1cc,0x2de92c6f,0x4a7484aa,0x5cb0a9dc,0x76f988da,
0x983e5152,0xa831c66d,0xb00327c8,0xbf597fc7,0xc6e00bf3,0xd5a79147,0x06ca6351,0x14292967,
0x27b70a85,0x2e1b2138,0x4d2c6dfc,0x53380d13,0x650a7354,0x766a0abb,0x81c2c92e,0x92722c85,
0xa2bfe8a1,0xa81a664b,0xc24b8b70,0xc76c51a3,0xd192e819,0xd6990624,0xf40e3585,0x106aa070,
0x19a4c116,0x1e376c08,0x2748774c,0x34b0bcb5,0x391c0cb3,0x4ed8aa4a,0x5b9cca4f,0x682e6ff3,
0x748f82ee,0x78a5636f,0x84c87814,0x8cc70208,0x90befffa,0xa4506ceb,0xbef9a3f7,0xc67178f2
};
static inline uint32_t rr(uint32_t x,int n){return (x>>n)|(x<<(32-n));}
static std::string sha256(const std::string& in){
 uint64_t bitlen=(uint64_t)in.size()*8; std::vector<uint8_t> m(in.begin(),in.end());
 m.push_back(0x80); while((m.size()%64)!=56)m.push_back(0);
 for(int i=7;i>=0;--i)m.push_back((bitlen>>(i*8))&255);
 uint32_t h[8]={0x6a09e667,0xbb67ae85,0x3c6ef372,0xa54ff53a,0x510e527f,0x9b05688c,0x1f83d9ab,0x5be0cd19};
 for(size_t off=0;off<m.size();off+=64){
  uint32_t w[64];
  for(int i=0;i<16;i++)w[i]=(uint32_t(m[off+4*i])<<24)|(uint32_t(m[off+4*i+1])<<16)|(uint32_t(m[off+4*i+2])<<8)|m[off+4*i+3];
  for(int i=16;i<64;i++){uint32_t s0=rr(w[i-15],7)^rr(w[i-15],18)^(w[i-15]>>3);uint32_t s1=rr(w[i-2],17)^rr(w[i-2],19)^(w[i-2]>>10);w[i]=w[i-16]+s0+w[i-7]+s1;}
  uint32_t a=h[0],b=h[1],c=h[2],d=h[3],e=h[4],f=h[5],g=h[6],hh=h[7];
  for(int i=0;i<64;i++){uint32_t S1=rr(e,6)^rr(e,11)^rr(e,25),ch=(e&f)^(~e&g),t1=hh+S1+ch+K[i]+w[i];uint32_t S0=rr(a,2)^rr(a,13)^rr(a,22),maj=(a&b)^(a&c)^(b&c),t2=S0+maj;hh=g;g=f;f=e;e=d+t1;d=c;c=b;b=a;a=t1+t2;}
  h[0]+=a;h[1]+=b;h[2]+=c;h[3]+=d;h[4]+=e;h[5]+=f;h[6]+=g;h[7]+=hh;
 }
 std::ostringstream o;o<<std::hex<<std::setfill('0');for(auto x:h)o<<std::setw(8)<<x;return o.str();
}

static std::string sha256d(const std::string& input) {
    // First SHA-256 produces a 64-character hexadecimal digest.
    std::string first = sha256(input);

    // Convert the digest into its original 32 raw bytes.
    std::string raw;
    raw.reserve(32);

    for (size_t i = 0; i < first.size(); i += 2) {
        unsigned int byte = 0;
        std::stringstream ss;
        ss << std::hex << first.substr(i, 2);
        ss >> byte;
        raw.push_back(static_cast<char>(byte));
    }

    // Second SHA-256 operates on the raw first digest.
    return sha256(raw);
}

static bool meets(const std::string& hash,int bits){
 int whole=bits/8, rem=bits%8;
 for(int i=0;i<whole;i++)if(hash[i*2]!='0'||hash[i*2+1]!='0')return false;
 if(rem){int v=std::stoi(hash.substr(whole*2,2),nullptr,16);if((v>>(8-rem))!=0)return false;}
 return true;
}
static std::string header(int64_t height,const std::string& prev,int64_t ts,int bits,int64_t reward,int64_t nonce){
 // Must exactly match Python json.dumps(sort_keys=True,separators=(',',':')) for these fields.
 return "{\"coinbase_value\":"+std::to_string(reward)+
 ",\"difficulty_bits\":"+std::to_string(bits)+
 ",\"height\":"+std::to_string(height)+
 ",\"note\":\"QBTC testnet prototype\",\"nonce\":"+std::to_string(nonce)+
 ",\"previous_hash\":\""+prev+"\",\"timestamp\":"+std::to_string(ts)+"}";
}
extern "C" JNIEXPORT jstring JNICALL
Java_org_qbtc_app_NativeMiner_nativeMine(JNIEnv* env,jobject,jlong height,jstring jprev,jlong ts,jint bits,jlong reward,jlong startNonce,jlong maxHashes){
 const char* p=env->GetStringUTFChars(jprev,nullptr);std::string prev(p);env->ReleaseStringUTFChars(jprev,p);
 auto begin=std::chrono::steady_clock::now();uint64_t tried=0;int64_t nonce=startNonce;
 std::string last;
 while(tried<(uint64_t)maxHashes){
  last=sha256d(header(height,prev,ts,bits,reward,nonce));
  tried++;
  if(meets(last,bits)){
   double sec=std::chrono::duration<double>(std::chrono::steady_clock::now()-begin).count();
   std::ostringstream out;out<<nonce<<"|"<<last<<"|"<<tried<<"|"<<std::fixed<<std::setprecision(6)<<sec;
   return env->NewStringUTF(out.str().c_str());
  }
  nonce++;
 }
 double sec=std::chrono::duration<double>(std::chrono::steady_clock::now()-begin).count();
 std::ostringstream out;out<<"NONE|"<<last<<"|"<<tried<<"|"<<std::fixed<<std::setprecision(6)<<sec;
 return env->NewStringUTF(out.str().c_str());
}
