#!/usr/bin/env python3
"""Repack official Termux Android arm64 AAPT2 dependency closure as executable app native libraries.
No system file changes or root required; only ordinary Android executable library packaging.
Source: https://github.com/termux/android-build-tools (16.0.0.4), Apache 2.0.
"""
import concurrent.futures as cf,hashlib,json,pathlib,re,shutil,subprocess,sys
root=pathlib.Path(__file__).resolve().parents[2]
work=pathlib.Path(sys.argv[1]).resolve();work.mkdir(parents=True,exist_ok=True)
patchelf=str(pathlib.Path(sys.argv[2]).resolve())
pkgs=[
("aapt2","pool/main/a/aapt2/aapt2_16.0.0.4-4_aarch64.deb","1b3e4d716670d78fed4a66e04a1ba92827a36fe3000e9bef98208392f3100050"),
("abseil-cpp","pool/main/a/abseil-cpp/abseil-cpp_20260817.0_aarch64.deb","b698963bb7096494ad928ce89cd869a53e6adf0b05f5f407b40fda9c85c6e2b0"),
("libprotobuf","pool/main/libp/libprotobuf/libprotobuf_2:36.2-1_aarch64.deb","daa3b9169e094644ba95c35d40a5cc283473144decc7dae8396c49cc51440815"),
("fmt","pool/main/f/fmt/fmt_1:12.2.1_aarch64.deb","562111c110ef5b8ebdfd0688c8d63c890aa255e0091567d2fabbe86f49a0b537"),
("libc++","pool/main/libc/libc++/libc++_30_aarch64.deb","53d0b84a7ba7459024257cb94d5b136fe13ef858567f65a8064b35950799f2ca"),
("libexpat","pool/main/libe/libexpat/libexpat_2.11.0_aarch64.deb","ac744cb7cd047997da4410ca11d356ca9c952aa474b14a0032414d5677e0fbf1"),
("libpng","pool/main/libp/libpng/libpng_1.6.59_aarch64.deb","32d61f0b1a60cf7283aa3a80e288737493df2c6b84c8c749606b77c94a10f2b2"),
("libzopfli","pool/main/libz/libzopfli/libzopfli_1.0.3-5_aarch64.deb","95cd7cb2209fbafb25825f5fcd4f86f021512175608e038b1c3d8d3fa0a4fe40"),
("zlib","pool/main/z/zlib/zlib_1.4_aarch64.deb","e3027565ae50bcd8ba5113c988b589754ae192c9cc3e6afbe3e4ed7c06b2598e")]
def run(*args):return subprocess.check_output(list(map(str,args)),text=True,stderr=subprocess.STDOUT)
def fetch(row):
 name,url,sha=row;deb=work/(name+".deb")
 if not deb.exists() or hashlib.sha256(deb.read_bytes()).hexdigest()!=sha:subprocess.run(["curl","-fsSL","--retry","2","--max-time","90","https://packages.termux.dev/apt/termux-main/"+url,"-o",str(deb)],check=True)
 assert hashlib.sha256(deb.read_bytes()).hexdigest()==sha,name
 out=work/name;out.mkdir(exist_ok=True);run("dpkg-deb","-x",deb,out)
 return out
with cf.ThreadPoolExecutor(6) as e: dirs=list(e.map(fetch,pkgs))
prefix=pathlib.Path("data/data/com.termux/files/usr")
files={}
for d in dirs:
 for f in (d/prefix/"lib").glob("*.so*"):
  if f.is_file() and f.read_bytes()[:4]==b"\x7fELF":files[f.name]=f
def need(f):return re.findall(r"Shared library: \[([^]]+)\]",run("readelf","-d",f))
def rename(n):
 if not n.startswith("lib") or ".so" not in n:raise ValueError(n)
 return n.split(".so")[0]+".so"
system={"libc.so","libm.so","libdl.so","liblog.so","libandroid.so","libz.so","libstdc++.so"}
aapt=dirs[0]/prefix/"bin/aapt2"
queue=[aapt]; seen={}; names={aapt:"libcronch_aapt2.so"}
while queue:
 f=queue.pop(0);outname=names[f]
 if outname in seen:continue
 seen[outname]=f
 for name in need(f):
  if name in system:continue
  if name not in files:raise ValueError(f"Unresolved {name}: {f}")
  target=files[name];dest=rename(name)
  names[target]=dest;queue.append(target)
outdir=root/"app/src/main/jniLibs/arm64-v8a";outdir.mkdir(parents=True,exist_ok=True)
records=[]
for name,src in seen.items():
 out=outdir/name;shutil.copyfile(src,out);out.chmod(0o755)
 args=[]
 for old in need(src):
  if old not in system and old!=rename(old):args.extend(["--replace-needed",old,rename(old)])
 if src!=aapt:args.extend(["--set-soname",name])
 run(patchelf,"--set-rpath","$ORIGIN",*args,out)
 for dep in need(out):
  if dep not in system and dep not in seen:raise ValueError("Missing packaged dependency "+dep)
 assert "AArch64" in run("readelf","-h",out)
 records.append({"file":name,"original":src.name,"sha256":hashlib.sha256(out.read_bytes()).hexdigest(),"dependencies":need(out)})
print("Verified Android arm64 ELF closure:",len(records),"files")
licenses=root/"app/src/main/assets/cronch_aapt2_licenses";licenses.mkdir(parents=True,exist_ok=True)
for d in dirs:
 for f in (d/prefix/"share").rglob("*"):
  if f.is_file() and ("license" in f.name.lower() or "copyright" in f.name.lower() or f.name=="NOTICE"):
   name=d.name+"-"+str(f.relative_to(d/prefix/"share")).replace("/","_")
   shutil.copyfile(f,licenses/name)
lock={"source_packages":[dict(package=n,path=p,sha256=s) for n,p,s in pkgs],"repacked_elf":records,"provenance":"Official Termux repository package index SHA256, Android NDK / AOSP; executable remains unprivileged. Native run requires Android arm64."}
(licenses/"source-lock.json").write_text(json.dumps(lock,indent=2)+"\n")
(root/"qa/modernoms/aapt2-package-lock.json").write_text(json.dumps(lock,indent=2)+"\n")
