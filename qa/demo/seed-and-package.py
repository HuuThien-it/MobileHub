#!/usr/bin/env python3
"""Build demo only from the exact verified Maven JAR. Isolated H2, loopback, synthetic data."""
import hashlib, os, re, shutil, subprocess, sys, tempfile, time, uuid, zipfile
from html.parser import HTMLParser
from http.cookiejar import CookieJar
from pathlib import Path
from urllib.error import HTTPError
from urllib.parse import urlencode, urlsplit
from urllib.request import build_opener, HTTPCookieProcessor, ProxyHandler, Request

JAR, CHECKOUT, OUT=map(lambda p:Path(p).resolve(),sys.argv[1:4])
SHA=subprocess.check_output(['git','-C',str(CHECKOUT),'rev-parse','HEAD'],text=True).strip()
assert SHA=='9e6c13ddd6ebc72d87b08cdfe939bd1f4d97fadd',SHA
assert subprocess.check_output(['git','-C',str(CHECKOUT),'status','--porcelain','--untracked-files=no'],text=True)==''
assert JAR.is_file() and JAR.parent.parent==CHECKOUT, JAR
SHORT=SHA[:7]; BASE='http://127.0.0.1:18087'; M_PASS='DemoManager2027!'; S_PASS='DemoStaff2027!'
checks=[]
def check(condition,title):
    assert condition,title
    checks.append(title); print('PASS',title,flush=True)
def new_id():return str(uuid.uuid4())
def sha256(p):
    with p.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
class Inputs(HTMLParser):
    def __init__(self,page):super().__init__();self.values={};self.feed(page)
    def handle_starttag(self,tag,attrs):
        a=dict(attrs)
        if tag=='input' and a.get('name') and 'value' in a:self.values.setdefault(a['name'],a['value'])
class Client:
    def __init__(self,user,password):
        self.o=build_opener(ProxyHandler({}),HTTPCookieProcessor(CookieJar()))
        status,path,_=self.post('/login',self.get('/login')[2],username=user,password=password)
        assert (status,path)==(200,'/products'),(status,path)
    def request(self,req):
        try:r=self.o.open(req,timeout=20)
        except HTTPError as e:r=e
        with r:return r.status,urlsplit(r.url).path,r.read().decode()
    def get(self,path):return self.request(BASE+path)
    def post(self,path,page,**form):
        form['_csrf']=Inputs(page).values['_csrf']
        return self.request(Request(BASE+path,data=urlencode(form).encode()))
def launch(root,log,seed=True):
    env=os.environ.copy()
    env.pop('MOBILEHUB_MANAGER_PASSWORD',None);env.pop('MOBILEHUB_STAFF_PASSWORD',None)
    profile=[]
    if seed:
        env.update(MOBILEHUB_MANAGER_PASSWORD=M_PASS,MOBILEHUB_STAFF_PASSWORD=S_PASS)
        profile=['--spring.profiles.active=demo']
    with log.open('w') as f:
        p=subprocess.Popen(['java','-Xms128m','-Xmx768m','-jar',str(root/'mobilehub.jar'),
          *profile,'--spring.datasource.url=jdbc:h2:file:./data/mobilehub-demo',
          '--spring.datasource.username=sa','--spring.datasource.password=','--server.address=127.0.0.1','--server.port=18087'],cwd=root,env=env,stdout=f,stderr=subprocess.STDOUT)
    try:
        for _ in range(90):
            if p.poll() is not None:raise RuntimeError('App exited; '+log.read_text()[-2000:])
            try:return p,Client('quanly',M_PASS),Client('nhanvien',S_PASS)
            except Exception:time.sleep(1)
        raise RuntimeError('Startup timeout')
    except BaseException:stop(p);raise
def stop(p):
    if p.poll() is None:
        p.terminate()
        try:p.wait(20)
        except subprocess.TimeoutExpired:p.kill();p.wait()
def row(page,needle):
    return next(x for x in re.findall(r'<tr\b[^>]*>.*?</tr>',page,re.S) if needle in x)
def receipt(client,p,n,key):
    page=client.get('/inventory')[2]
    return client.post('/manage/inventory/replenish',page,id=p,quantity=n,requestId=key)
def change(client,p,n,add='true'):
    return client.post('/cart/change',client.get('/products')[2],id=p,quantity=n,add=add)

evidence=Path('qa-evidence').resolve();evidence.mkdir(exist_ok=True);OUT.mkdir(exist_ok=True)
with tempfile.TemporaryDirectory(prefix='mobilehub-demo-') as t:
    root=Path(t)/('MobileHub-Demo-'+SHORT);root.mkdir();(root/'data').mkdir();shutil.copy2(JAR,root/'mobilehub.jar')
    p,m,s=launch(root,evidence/'demo-server.log')
    try:
        check(True,'fresh H2 database and both role logins')
        check('Chưa có sản phẩm' in m.get('/inventory')[2] and 'Chưa có phiếu nhập' in m.get('/inventory')[2],'inventory empty states')
        empty=s.get('/cart')[2];check('Giỏ hàng đang trống' in empty and 'quoteId' not in Inputs(empty).values,'empty cart has no quote')
        check(m.get('/cart')[0]==403 and '/manage/inventory/replenish' not in s.get('/inventory')[2] and 'Lịch sử nhập hàng' not in s.get('/inventory')[2],'role-specific HTTP authorization and UI')
        fixtures=[('DEMO-CAP','Cáp sạc USB-C 1m','Anker',100000,6,5),('DEMO-OP','Ốp lưng trong suốt','MobileHub',50000,3,4),('DEMO-IP15','iPhone 15 128GB','Apple',16990000,12,8),('DEMO-S24','Samsung Galaxy S24','Samsung',17990000,12,5),('DEMO-RN13','Redmi Note 13','Xiaomi',3990000,12,0),('DEMO-PIN','Pin dự phòng 10.000mAh','Anker',499000,12,7)]
        ids={}
        for sku,name,brand,price,warranty,qty in fixtures:
            status,path,page=m.post('/manage/products',m.get('/products')[2],sku=sku,name=name,brand=brand,price=price,warranty=warranty)
            assert status==200 and path=='/products' and sku in page,(status,path,sku)
            found=row(m.get('/products?q='+sku)[2],sku)
            ids[sku]=re.search(r'action="/manage/products/([a-zA-Z0-9-]+)"',found).group(1)
            if qty:assert 'Nhập hàng thành công' in receipt(m,ids[sku],qty,new_id())[2],sku
        a,b=ids['DEMO-CAP'],ids['DEMO-OP'];check('DEMO-RN13' in s.get('/inventory')[2] and 'Tồn bằng 0' in m.get('/inventory')[2],'visible zero stock and seeded catalog')
        k=new_id();r=receipt(m,a,3,k);assert 'Tồn sau phiếu: 8' in r[2];receipt(m,a,2,new_id())
        replay=receipt(m,a,3,k)[2];check('Đã xác minh phiếu nhập cũ; không nhập thêm' in replay and 'Tồn sau phiếu: 8' in replay,'receipt replay returns original result without claiming new import')
        inv=m.get('/inventory')[2];rrow=row(inv,k);check('Tồn ngay sau phiếu' in inv and 'inv-receipt-result' in rrow and '>8</span>' in rrow,'receipt result visible after page reload')
        check('>10</span>' in row(inv,'DEMO-CAP'),'current stock is 10 after replay')
        bad=receipt(m,a,0,new_id())[2];check('Số lượng' in bad and 'Nhập hàng thành công' not in bad,'invalid replenishment rejected')
        change(s,a,1);change(s,a,1);change(s,b,1)
        t1=s.get('/cart')[2];t2=s.get('/cart')[2];q1=Inputs(t1).values['quoteId'];q2=Inputs(t2).values['quoteId']
        check(q1==q2 and '250.000' in t1 and '250.000' in t2 and 'DEMO-CAP' in t2,'stable quote across two tabs; SKU and total correct')
        change(s,a,2,'false');check(Inputs(s.get('/cart')[2]).values['quoteId']==q1,'no-op quantity update retains quote')
        change(s,a,999);check('250.000' in s.get('/cart')[2],'excess quantity preserves cart')
        bad=s.post('/cart/checkout',t1,requestId=q1,quoteId=q1,simulateFailure='true');check(bad[1]=='/cart' and 'Thanh toán mô phỏng thất bại' in bad[2] and '250.000' in bad[2],'payment failure retains cart')
        page=s.get('/cart')[2];check(Inputs(page).values['quoteId']==q1,'failed payment keeps unchanged quote')
        success=s.post('/cart/checkout',t1,requestId=q1,quoteId=q1,simulateFailure='false');order=success[1]
        check(order.startswith('/orders/') and '250.000' in success[2] and 'DEMO-CAP' in success[2] and 'DEMO-OP' in success[2],'first tab checkout completes exact order with historical SKU')
        empty=s.get('/cart')[2];check('Giỏ hàng đang trống' in empty and 'quoteId' not in Inputs(empty).values,'successful sale clears cart only after commit')
        replay=s.post('/cart/checkout',t1,requestId=q1,quoteId=q1,simulateFailure='false');check(replay[1]==order,'same-key replay returns original order')
        diff=s.post('/cart/checkout',t1,requestId=new_id(),quoteId=q1,simulateFailure='false');check(diff[1]=='/cart' and 'Bán hàng thành công' not in diff[2],'consumed quote cannot create another order')
        inv=m.get('/inventory')[2];check('>8</span>' in row(inv,'DEMO-CAP') and '>3</span>' in row(inv,'DEMO-OP'),'stock decreases exactly once: 8 and 3')
        prod=m.get('/products?q=DEMO-CAP')[2];edit=m.post('/manage/products/'+a,prod,name='Cáp sạc USB-C 1m (mẫu mới)',brand='Anker',price=120000,warranty=6);check(edit[0]==200 and 'mẫu mới' in edit[2],'catalog edit after sale')
        detail=m.get(order)[2];check('100.000' in detail and '250.000' in detail and 'mẫu mới' not in detail and 'DEMO-CAP' in detail,'sale-time data unchanged after catalog edit')
        # One discontinued, zero-stock demonstration item; staff must not see it.
        z=ids['DEMO-RN13'];m.post('/manage/products/'+z+'/discontinue',m.get('/products')[2]);check('DEMO-RN13' in m.get('/inventory')[2] and 'DEMO-RN13' not in s.get('/inventory')[2],'inactive product scoped by role')
        # Add another active zero-stock item for the staff empty-stock test.
        m.post('/manage/products',m.get('/products')[2],sku='DEMO-ZERO',name='Cáp Lightning (hết hàng)',brand='MobileHub',price=99000,warranty=6)
        check('DEMO-ZERO' in s.get('/inventory')[2],'active zero-stock fixture available')
    finally:stop(p)
    p,m,s=launch(root,evidence/'demo-restart-server.log',seed=False)
    try:
        check('250.000' in m.get(order)[2] and 'DEMO-CAP' in s.get(order)[2],'file H2 restart preserves order and SKU')
        inv=m.get('/inventory')[2];check('>8</span>' in row(inv,'DEMO-CAP') and '>8</span>' in row(inv,k),'restart preserves current stock and historical receipt result')
        check('DEMO-ZERO' in s.get('/products')[2],'restart preserves demo catalog')
        for client,paths in ((m,['/products','/inventory','/orders',order]),(s,['/products','/inventory','/cart','/orders',order])):
            assert all(client.get(path)[:2]==(200,path) for path in paths)
        check(True,'all expected authenticated UI routes return HTTP 200 after restart')
    finally:stop(p)
    assert (root/'data/mobilehub-demo.mv.db').is_file()
    assert not (root/'data/mobilehub-demo.lock.db').exists()
    readme=f'''MOBILEHUB G08 — UI/UX DEMO (H2 riêng)
Exact candidate: {SHA}
Branch feature/thien-uiux-handoff-20270102 — PR #36 (candidate, chờ nhóm merge).
Java 21 / Spring Boot 3.5.6 / Salespoint 10.1.0 / H2 file.

WINDOWS: giải nén toàn bộ ZIP, mở thư mục, chạy START_MOBILEHUB.cmd. Cần Java 21 (java -version).
Truy cập http://127.0.0.1:8080 sau khi server khởi động. Đóng cửa sổ server (Ctrl+C) trước khi sao lưu/reset.
Mac/Linux: từ thư mục đã giải nén: java -Xms128m -Xmx768m -jar mobilehub.jar --spring.datasource.url=jdbc:h2:file:./data/mobilehub-demo --server.address=127.0.0.1 --server.port=8080
DB đã được seed và chạy lại kiểm chứng ở profile mặc định, không cần mật khẩu môi trường. Không thêm profile demo khi chạy bản đã seed.
Tài khoản demo đã được seed trong DB:
  Quản lý: quanly / {M_PASS}
  Nhân viên: nhanvien / {S_PASS}
Chỉ dùng mật khẩu fixture cho bản demo cục bộ; không dùng DB hoặc mật khẩu thật của nhóm.

Có 7 SKU demo, một sản phẩm ngừng bán, một SKU hết hàng; nhiều phiếu nhập và một đơn COMPLETED có snapshot SKU/tên/giá/SL/thành tiền.
DEMO-CAP: tồn hiện tại 8; có phiếu lịch sử tồn 8 và 10; giá hiện tại 120.000đ, đơn cũ 100.000đ/chiếc.
Đơn mẫu: 2 cáp + 1 ốp = 250.000đ. DEMO-OP tồn 3. Staff thấy đơn của mình.
Dùng TEST-CHECKLIST.md. Không chạy trên DB nhóm. Muốn reset, tắt app và giải nén ZIP gốc sang thư mục mới.

Maven H2 verify 61 tests; smoke qua HTTP và restart thực tế: {len(checks)} assertions đạt. Chưa phải nghiệm thu trực quan UI/UX, SP11 hoặc production.
JAR SHA256: {sha256(root/'mobilehub.jar')}
DB SHA256: {sha256(root/'data/mobilehub-demo.mv.db')}
'''
    (root/'README.txt').write_text(readme,encoding='utf-8')
    (root/'RUN_SERVER.cmd').write_bytes(b'@echo off\r\ncd /d "%~dp0"\r\nwhere java >nul 2>&1 || (echo Java 21 is required. & pause & exit /b 1)\r\nif not exist "data\\mobilehub-demo.mv.db" (echo Restore the complete demo ZIP first. & pause & exit /b 1)\r\njava -version\r\njava -Xms128m -Xmx768m -jar mobilehub.jar --spring.datasource.url=jdbc:h2:file:./data/mobilehub-demo --server.address=127.0.0.1 --server.port=8080\r\nif errorlevel 1 pause\r\n')
    (root/'START_MOBILEHUB.cmd').write_bytes(b'@echo off\r\ncd /d "%~dp0"\r\nstart "MobileHub local server" cmd /k call "%~dp0RUN_SERVER.cmd"\r\necho Wait for the server to start, then open http://127.0.0.1:8080\r\n timeout /t 8 /nobreak >nul\r\nstart "" http://127.0.0.1:8080\r\n')
    (root/'TEST-CHECKLIST.md').write_text('''# G08 — Checklist UI/UX (H2 demo)
- [ ] Login/role: MANAGER không vào cart, STAFF không thấy nhập hàng; logout đúng.
- [ ] Inventory: tồn dương/0, sản phẩm inactive theo vai trò; form không chọn hàng inactive, đối soát thiếu dữ liệu bằng fixture riêng.
- [ ] Nhập số nguyên dương; thử 0/âm/thập phân/quá giới hạn, không đổi tồn khi lỗi.
- [ ] Lịch sử phiếu: số lượng nhập khác tồn sau phiếu; reload vẫn đúng. Replay đúng mã nếu mô phỏng retry, không nhập thêm.
- [ ] Staff thêm sản phẩm trùng, sửa/xóa, tổng VND, SKU dễ phân biệt.
- [ ] Hai tab cart không đổi: cùng quote; giá/lượng/thông tin thay đổi: báo giá mới; giỏ rỗng không xác nhận.
- [ ] Thanh toán mô phỏng fail giữ giỏ, success chuyển chi tiết đơn và giảm tồn một lần.
- [ ] Refresh/replay sau commit không tạo đơn mới; tình huống pending dùng fixture cô lập.
- [ ] Mở đơn mẫu: SKU/tên/giá lịch sử đúng dù catalog đã đổi (DEMO-CAP giá mới 120.000, đơn cũ 100.000).
- [ ] Đổi tên/giá/ngừng bán và xem lại lịch sử, không làm sai dữ liệu cũ.
- [ ] Chrome/Edge desktop 1366/1920, phone 360/390, tablet 768: layout, scroll, buttons, focus, contrast, reduced-motion/login 3D fallback.
- [ ] Empty states, phản hồi lỗi/thành công, ngắt/kết nối lại, refresh/restart file H2.
- [ ] Legacy thiếu snapshot là fixture riêng: lỗi kiểm soát, tuyệt đối không làm giả SKU từ catalog.

Mỗi lỗi ghi commit, role, trình duyệt, viewport, bước tái hiện, expected/actual, screenshot và severity. Demo là bản thử, chưa phải nghiệm thu sản phẩm.
''',encoding='utf-8')
    (root/'SMOKE-PASS.txt').write_text('\n'.join('PASS '+x for x in checks)+'\n',encoding='utf-8')
    archive=OUT/(root.name+'.zip')
    with zipfile.ZipFile(archive,'w',zipfile.ZIP_DEFLATED,compresslevel=6) as z:
        for f in sorted(root.rglob('*')):
            if f.is_file():z.write(f,Path(root.name)/f.relative_to(root))
    with zipfile.ZipFile(archive) as z:assert z.testzip() is None
    print('DEMO ZIP',archive.name,'sha256',sha256(archive),'bytes',archive.stat().st_size,'checks',len(checks),flush=True)
