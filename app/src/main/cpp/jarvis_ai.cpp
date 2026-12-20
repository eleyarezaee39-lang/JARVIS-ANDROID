#include <jni.h>
#include <android/log.h>
#include "llama.h"
#include <algorithm>
#include <string>
#include <vector>
#include <utility>
#include <thread>
#define JLOGE(...) __android_log_print(ANDROID_LOG_ERROR, "JARVIS-AI", __VA_ARGS__)
static llama_model *g_model=nullptr;
static llama_context *g_context=nullptr;
static const llama_vocab *g_vocab=nullptr;
static llama_sampler *g_sampler=nullptr;
static llama_batch_ext *g_batch=nullptr;
static llama_pos g_position=0;
static bool g_backend_ready=false;
static void clear_runtime(){
 if(g_batch){llama_batch_ext_free(g_batch);g_batch=nullptr;}
 if(g_sampler){llama_sampler_free(g_sampler);g_sampler=nullptr;}
 if(g_context){llama_free(g_context);g_context=nullptr;}
 if(g_model){llama_model_free(g_model);g_model=nullptr;}
 g_vocab=nullptr;g_position=0;
}
static bool append_token(llama_token token,llama_pos position,bool output){
 int32_t i=llama_batch_ext_add_token(g_batch,0,token);
 if(i<0)return false;
 if(!llama_batch_ext_set_pos(g_batch,i,&position))return false;
 return llama_batch_ext_set_output_logits(g_batch,i,output);
}
extern "C" JNIEXPORT jstring JNICALL
Java_com_jarvis_assistant_LocalLlamaEngine_loadModel(JNIEnv *env,jobject,jstring jpath){
 clear_runtime();
 if(!g_backend_ready){llama_backend_init();g_backend_ready=true;}
 const char *path=env->GetStringUTFChars(jpath,nullptr);
 llama_model_params mp=llama_model_default_params();mp.n_gpu_layers=0;
 g_model=llama_model_load_from_file(path,mp);
 env->ReleaseStringUTFChars(jpath,path);
 if(!g_model)return env->NewStringUTF("مدل بارگذاری نشد؛ سازگاری فایل و فضای آزاد را بررسی کن.");
 llama_context_params cp=llama_context_default_params();
 unsigned int cores=std::thread::hardware_concurrency();int threads=cores==0?2:std::max(1,std::min(4,(int)cores));
 cp.n_ctx=2048;cp.n_batch=128;cp.n_ubatch=128;cp.n_threads=threads;cp.n_threads_batch=threads;cp.no_perf=true;
 g_context=llama_init_from_model(g_model,cp);
 if(!g_context){clear_runtime();return env->NewStringUTF("ساخت حافظه پردازش مدل ناموفق بود؛ مدل سبک‌تری امتحان کن.");}
 g_vocab=llama_model_get_vocab(g_model);
 g_batch=llama_batch_ext_init(g_context);
 g_sampler=llama_sampler_chain_init(llama_sampler_chain_default_params());
 if(g_sampler)llama_sampler_chain_add(g_sampler,llama_sampler_init_greedy());
 if(!g_batch||!g_sampler){clear_runtime();return env->NewStringUTF("آماده‌سازی موتور هوش مصنوعی ناموفق بود.");}
 return env->NewStringUTF("OK");
}
extern "C" JNIEXPORT jstring JNICALL
Java_com_jarvis_assistant_LocalLlamaEngine_generate(JNIEnv *env,jobject,jstring jprompt,jint max_tokens){
 if(!g_model||!g_context||!g_vocab||!g_batch||!g_sampler)return env->NewStringUTF("ابتدا یک مدل GGUF را بارگذاری کن.");
 const char *pc=env->GetStringUTFChars(jprompt,nullptr);std::string prompt(pc);env->ReleaseStringUTFChars(jprompt,pc);
 const std::string chatPrefix="JARVIS_CHAT_V1\n";
 if(prompt.rfind(chatPrefix,0)==0){
  std::vector<std::pair<std::string,std::string>> owned;
  size_t offset=chatPrefix.size();
  while(offset<prompt.size()){
   size_t roleEnd=prompt.find('\x1F',offset);
   if(roleEnd==std::string::npos)break;
   size_t contentEnd=prompt.find('\x1E',roleEnd+1);
   if(contentEnd==std::string::npos)break;
   owned.emplace_back(prompt.substr(offset,roleEnd-offset),prompt.substr(roleEnd+1,contentEnd-roleEnd-1));
   offset=contentEnd+1;
  }
  if(!owned.empty()){
   std::vector<llama_chat_message> messages;
   messages.reserve(owned.size());
   for(const auto & item:owned)messages.push_back({item.first.c_str(),item.second.c_str()});
   const char * tmpl=llama_model_chat_template(g_model,nullptr);
   bool formatted_ok=false;
   if(tmpl){
    size_t capacity=std::max((size_t)4096,prompt.size()*4+512);
    std::vector<char> formatted(capacity);
    int32_t written=llama_chat_apply_template(tmpl,messages.data(),messages.size(),true,formatted.data(),(int32_t)formatted.size());
    if(written>0){
     if((size_t)written>=formatted.size()){
      formatted.resize((size_t)written+1);
      written=llama_chat_apply_template(tmpl,messages.data(),messages.size(),true,formatted.data(),(int32_t)formatted.size());
     }
     if(written>0&&(size_t)written<formatted.size()){
      prompt.assign(formatted.data(),(size_t)written);
      formatted_ok=true;
     }
    }
   }
   if(!formatted_ok){
    prompt.clear();
    for(const auto & item:owned){
     prompt+=item.first;
     prompt+=": ";
     prompt+=item.second;
     prompt+="\n";
    }
    prompt+="assistant: ";
   }
  }
 }
 int32_t needed=-llama_tokenize(g_vocab,prompt.c_str(),(int32_t)prompt.size(),nullptr,0,true,true);
 if(needed<=0||needed>1800)return env->NewStringUTF("متن گفتگو بیش از ظرفیت فعلی مدل است. گفتگو را کوتاه‌تر کن.");
 std::vector<llama_token> tokens((size_t)needed);
 int32_t count=llama_tokenize(g_vocab,prompt.c_str(),(int32_t)prompt.size(),tokens.data(),(int32_t)tokens.size(),true,true);
 if(count<0)return env->NewStringUTF("تبدیل متن به ورودی مدل ناموفق بود.");
 tokens.resize((size_t)count);
 llama_memory_clear(llama_get_memory(g_context),true);g_position=0;
 for(int32_t off=0;off<count;off+=128){
  llama_batch_ext_clear(g_batch);int32_t n=std::min(128,count-off);
  for(int32_t i=0;i<n;++i){int32_t ti=off+i;if(!append_token(tokens[(size_t)ti],g_position+i,ti==count-1))return env->NewStringUTF("ساخت batch ورودی مدل ناموفق بود.");}
  if(llama_process(g_context,LLAMA_PROCESS_TYPE_DECODE,g_batch)!=0)return env->NewStringUTF("پردازش متن توسط مدل ناموفق بود.");
  g_position+=n;
 }
 std::string answer;int limit=std::max(1,std::min((int)max_tokens,512));
 for(int i=0;i<limit;++i){
  llama_token t=llama_sampler_sample(g_sampler,g_context,-1);if(llama_vocab_is_eog(g_vocab,t))break;
  llama_sampler_accept(g_sampler,t);char piece[512];int n=llama_token_to_piece(g_vocab,t,piece,sizeof(piece),0,true);
  if(n>0)answer.append(piece,(size_t)n);
  llama_batch_ext_clear(g_batch);if(!append_token(t,g_position,true))break;
  if(llama_process(g_context,LLAMA_PROCESS_TYPE_DECODE,g_batch)!=0)break;++g_position;
 }
 if(answer.empty())answer="مدل پاسخی تولید نکرد. ممکن است قالب این مدل با موتور فعلی سازگار نباشد.";
 return env->NewStringUTF(answer.c_str());
}
extern "C" JNIEXPORT void JNICALL
Java_com_jarvis_assistant_LocalLlamaEngine_release(JNIEnv *,jobject){
 clear_runtime();if(g_backend_ready){llama_backend_free();g_backend_ready=false;}
}
