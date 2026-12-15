#include <jni.h>
#include <errno.h>
#include <fcntl.h>
#include <poll.h>
#include <signal.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/prctl.h>
#include <sys/wait.h>
#include <termios.h>
#include <unistd.h>

#define PTY(name) Java_com_pocketlinux_pocket_1linux_Pty_##name
#define OBJ JNIEnv *e __attribute__((unused)), jobject self __attribute__((unused))
static void free_list(char **v){
    if(v){for(int i=0;v[i];i++)free(v[i]);free(v);}
}
static char **strings(JNIEnv *e,jobjectArray array){
    int len=(*e)->GetArrayLength(e,array);
    if(!len||len>256)return NULL;
    char **v=calloc((size_t)len+1,sizeof(char*));
    if(!v)return NULL;
    for(int i=0;i<len;i++){
        jstring s=(*e)->GetObjectArrayElement(e,array,i);
        if(!s){free_list(v);return NULL;}
        const char *p=(*e)->GetStringUTFChars(e,s,NULL);
        if(p){v[i]=strdup(p);(*e)->ReleaseStringUTFChars(e,s,p);}
        (*e)->DeleteLocalRef(e,s);
        if(!v[i]){free_list(v);return NULL;}
    }
    return v;
}
static int size_pty(int fd,int columns,int rows){
    struct winsize ws={.ws_row=(unsigned short)rows,.ws_col=(unsigned short)columns};
    return ioctl(fd,TIOCSWINSZ,&ws);
}
JNIEXPORT jlong JNICALL PTY(spawn)(OBJ,jobjectArray args,jobjectArray env,jint cols,jint rows,jboolean discard){
    char **av=strings(e,args),**ev=strings(e,env);
    int master=-1,slave=-1,nullfd=-1,unlock=0;
    unsigned int number=0;
    char path[64];
    jlong result=-ENOMEM;
    if(!av||!ev)goto done;
    master=open("/dev/ptmx",O_RDWR|O_NOCTTY|O_CLOEXEC|O_NONBLOCK);
    if(master<0||ioctl(master,TIOCSPTLCK,&unlock)<0||ioctl(master,TIOCGPTN,&number)<0)goto fail;
    snprintf(path,sizeof(path),"/dev/pts/%u",number);
    slave=open(path,O_RDWR|O_NOCTTY|O_CLOEXEC);
    if(slave<0||size_pty(slave,cols,rows)<0)goto fail;
    if(discard){nullfd=open("/dev/null",O_WRONLY|O_CLOEXEC);if(nullfd<0)goto fail;}
    pid_t parent=getpid();
    sigset_t empty; sigemptyset(&empty);
    pid_t child=fork();
    if(child<0)goto fail;
    if(!child){
        close(master);
        if(prctl(PR_SET_PDEATHSIG,SIGKILL,0,0,0)<0||getppid()!=parent)_exit(125);
        sigprocmask(SIG_SETMASK,&empty,NULL);
        signal(SIGPIPE,SIG_DFL); signal(SIGCHLD,SIG_DFL); signal(SIGHUP,SIG_DFL);
        signal(SIGINT,SIG_DFL); signal(SIGQUIT,SIG_DFL); signal(SIGTERM,SIG_DFL);
        if(setsid()<0||ioctl(slave,TIOCSCTTY,0)<0)_exit(125);
        if(dup2(slave,0)<0||dup2(discard?nullfd:slave,1)<0||dup2(slave,2)<0)_exit(125);
        if(slave>2)close(slave);
        if(nullfd>2)close(nullfd);
        execve(av[0],av,ev);
        _exit(errno==ENOENT?127:126);
    }
    result=((jlong)child<<32)|(unsigned int)master;
    master=-1;
    goto done;
fail:
    result=-errno;
done:
    if(master>=0)close(master);
    if(slave>=0)close(slave);
    if(nullfd>=0)close(nullfd);
    free_list(av);free_list(ev);return result;
}
JNIEXPORT jint JNICALL PTY(receive)(OBJ,jint fd,jbyteArray dest,jint ms){
    struct pollfd p={.fd=fd,.events=POLLIN};
    int ready=poll(&p,1,ms);
    if(ready<=0)return ready<0&&errno!=EINTR?-1:0;
    jbyte buf[16384];
    jsize len=(*e)->GetArrayLength(e,dest);
    ssize_t n=read(fd,buf,len>16384?16384:(size_t)len);
    if(n>0){(*e)->SetByteArrayRegion(e,dest,0,(jsize)n,buf);return (jint)n;}
    return n<0&&(errno==EAGAIN||errno==EINTR)?0:-1;
}
JNIEXPORT jint JNICALL PTY(send)(OBJ,jint fd,jbyteArray src,jint from){
    jbyte buf[8192];
    int n=(*e)->GetArrayLength(e,src)-from;
    if(from<0||n<=0)return -1;
    if(n>8192)n=8192;
    (*e)->GetByteArrayRegion(e,src,from,n,buf);
    ssize_t wrote=write(fd,buf,(size_t)n);
    return wrote<0&&(errno==EAGAIN||errno==EINTR)?0:(jint)wrote;
}
JNIEXPORT jint JNICALL PTY(status)(OBJ,jint pid){
    int st=0;
    pid_t p=waitpid(pid,&st,WNOHANG);
    if(!p||(p<0&&errno==EINTR))return -1000;
    if(p<0)return -1;
    return WIFEXITED(st)?WEXITSTATUS(st):128+WTERMSIG(st);
}
JNIEXPORT jboolean JNICALL PTY(resize)(OBJ,jint fd,jint c,jint r){return size_pty(fd,c,r)==0;}
JNIEXPORT void JNICALL PTY(signalGroup)(OBJ,jint pid,jint sig){
    if(pid>1 && kill(-pid,sig)<0 && errno==ESRCH)kill(pid,sig);
}
JNIEXPORT void JNICALL PTY(closeMaster)(OBJ,jint fd){close(fd);}
