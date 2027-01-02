#!/usr/bin/env python3
"""Synthetic legacy/upgrade HTTP fixture. Never connects to any non-loopback database."""
import os, re, subprocess, sys, time, uuid
from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import urlencode, urlsplit
from urllib.request import build_opener, HTTPCookieProcessor, Request, urlopen
from http.cookiejar import CookieJar

assert os.environ.get("GITHUB_ACTIONS") == "true" and os.environ.get("MOBILEHUB_MYSQL_QA") == "true"
mode=sys.argv[1]
assert mode in {"manual","hibernate"}
legacy_jar=Path(sys.argv[2]).resolve()
candidate_jar=Path(sys.argv[3]).resolve()
evidence=Path("qa-evidence")
evidence.mkdir(exist_ok=True)
port="18080"
base="http://127.0.0.1:"+port
password="QA-Fake-Password-Only"
mysql=["mysql","--protocol=tcp","--host=127.0.0.1","--port="+os.environ["QA_MYSQL_PORT"],"--user=mobilehub_qa","--database=mobilehub_mysql_qa","--batch","--skip-column-names","--binary-as-hex","--default-character-set=utf8mb4"]
def sql(query):
    return subprocess.check_output(mysql+["-e",query],text=True).strip()
def expect(query, expected):
    result=sql(query)
    print("SQL ASSERT",query,"=>",repr(result),flush=True)
    assert result==str(expected),(query,result,expected)
def import_file(path):
    with open(path,"rb") as f:
        subprocess.run(mysql,stdin=f,check=True)
def new_id(): return str(uuid.uuid4())
def safe(value):
    assert re.fullmatch(r"[a-zA-Z0-9-]+",value),value
    return "'"+value+"'"
class Inputs(HTMLParser):
    def __init__(self, html):
        super().__init__(); self.values={}; self.feed(html)
    def handle_starttag(self,tag,attrs):
        a=dict(attrs)
        if tag=="input" and a.get("name") and "value" in a:
            self.values.setdefault(a["name"],a["value"])
class Client:
    def __init__(self,user):
        self.opener=build_opener(HTTPCookieProcessor(CookieJar()))
        self.post("/login",self.get("/login")[1],username=user,password=password)
        path, html=self.get("/products")
        assert path=="/products",path
    def get(self,path):
        with self.opener.open(base+path,timeout=20) as resp:
            return urlsplit(resp.url).path,resp.read().decode()
    def post(self,path,page,**form):
        form["_csrf"]=Inputs(page).values["_csrf"]
        with self.opener.open(Request(base+path,data=urlencode(form).encode()),timeout=30) as resp:
            return urlsplit(resp.url).path,resp.read().decode()
def start(jar,tag,ddl):
    env=os.environ.copy()
    env.update(MOBILEHUB_DB_URL=os.environ["QA_JDBC"],MOBILEHUB_DB_USER="mobilehub_qa",
               MOBILEHUB_DB_PASSWORD=os.environ["MYSQL_PWD"],MOBILEHUB_MANAGER_PASSWORD=password,
               MOBILEHUB_STAFF_PASSWORD=password)
    with (evidence/(tag+".log")).open("w") as out:
        process=subprocess.Popen(["java","-jar",str(jar),"--spring.profiles.active=mysql,demo",
            "--server.address=127.0.0.1","--server.port="+port,"--spring.jpa.hibernate.ddl-auto="+ddl],
            env=env,stdout=out,stderr=subprocess.STDOUT)
    try:
        for _ in range(120):
            if process.poll() is not None: raise RuntimeError("App exited "+str(process.returncode))
            try:
                Client("quanly")
                return process
            except Exception:
                time.sleep(1)
        raise RuntimeError("App readiness timeout")
    except BaseException:
        stop(process)
        raise
def stop(process):
    if process.poll() is None:
        process.terminate()
        try: process.wait(timeout=25)
        except subprocess.TimeoutExpired:
            process.kill();process.wait()
def receipt(client,p,key,qty):
    page=client.get("/inventory")[1]
    path,html=client.post("/manage/inventory/replenish",page,id=p,requestId=key,quantity=qty)
    assert path=="/inventory",path
    return html
def sale(client,p,new):
    page=client.get("/products")[1]
    path,_=client.post("/cart/change",page,id=p,quantity=1,add="true")
    assert path=="/cart",path
    page=client.get("/cart")[1]
    vals=Inputs(page).values
    args={"requestId":vals["requestId"],"simulateFailure":"false"}
    if new:
        refreshed=Inputs(client.get("/cart")[1]).values
        assert refreshed["quoteId"]==vals["quoteId"],"unchanged two-tab quote became stale"
        args.update(quoteId=vals["quoteId"],requestId=new_id())
    path,_=client.post("/cart/checkout",page,**args)
    assert path.startswith("/orders/"),path
    return path.split("/")[-1],args
def row_dump(table,where):
    return sql(f"SELECT * FROM {table} WHERE {where}")

expect("SELECT DATABASE()","mobilehub_mysql_qa")
assert sql("SELECT VERSION()").startswith("8.0.")
expect("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()",0)
import_file("database/schema.sql")
legacy=start(legacy_jar,"legacy-app","update")
try:
    manager=Client("quanly");staff=Client("nhanvien")
    manager.post("/manage/products",manager.get("/products")[1],sku="QA-MIG-001",name="Synthetic device",brand="QA",price=125000,warranty=12)
    p=sql("SELECT product_id FROM product WHERE sku='QA-MIG-001'")
    key=new_id()
    receipt(manager,p,key,5)
    legacy_order,legacy_args=sale(staff,p,False)
finally: stop(legacy)
qorder=safe(legacy_order); qp=safe(p); qreceipt=safe(key)
expect("SELECT COUNT(*) FROM orders WHERE order_status='COMPLETED'",1)
expect("SELECT COUNT(*) FROM sale_request",1)
expect("SELECT COUNT(*) FROM stock_receipt",1)
expect(f"SELECT CAST(quantity_amount AS SIGNED) FROM unique_inventory_item WHERE product_product_id={qp}",4)
expect("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='order_line_snapshot'",0)
legacy_sale=sql(f"SELECT id,actor,order_id,quote_fingerprint,request_id FROM sale_request WHERE order_id={qorder}")
legacy_receipt=sql(f"SELECT id,actor,product_id,quantity,received_at,sku FROM stock_receipt WHERE id={qreceipt}")
legacy_saved=row_dump("orders",f"order_id={qorder}")
legacy_lines=sql(f"SELECT ol.* FROM order_line ol JOIN orders_order_lines o ON ol.order_line_id=o.order_lines_order_line_id WHERE o.order_order_id={qorder}")
with (evidence/"legacy-backup.sql").open("w") as out:
    subprocess.run(["mysqldump","--protocol=tcp","--host=127.0.0.1","--port="+os.environ["QA_MYSQL_PORT"],"--user=mobilehub_qa","--no-tablespaces","--single-transaction","--skip-lock-tables","--hex-blob","mobilehub_mysql_qa"],stdout=out,check=True)
if mode=="manual":
    import_file("database/migrations/20270102-sales-integrity-mysql.sql")
candidate=start(candidate_jar,"candidate-app","validate" if mode=="manual" else "update")
try:
    expect("SELECT COUNT(*) FROM order_line_snapshot",0)
    expect("SELECT COUNT(*) FROM sale_request WHERE actor_id IS NULL AND quote_id IS NULL AND session_fingerprint IS NULL AND cart_id IS NULL AND cart_revision IS NULL",1)
    expect("SELECT COUNT(*) FROM stock_receipt WHERE actor_id IS NULL AND request_id IS NULL AND resulting_quantity IS NULL",1)
    assert sql(f"SELECT id,actor,order_id,quote_fingerprint,request_id FROM sale_request WHERE order_id={qorder}")==legacy_sale
    assert sql(f"SELECT id,actor,product_id,quantity,received_at,sku FROM stock_receipt WHERE id={qreceipt}")==legacy_receipt
    assert row_dump("orders",f"order_id={qorder}")==legacy_saved
    assert sql(f"SELECT ol.* FROM order_line ol JOIN orders_order_lines o ON ol.order_line_id=o.order_lines_order_line_id WHERE o.order_order_id={qorder}")==legacy_lines
    manager=Client("quanly");staff=Client("nhanvien")
    # Both legacy retries are rejected; no reconstruction of missing binding/result.
    assert "Lỗi dữ liệu" in receipt(manager,p,key,5)
    legacy_path,legacy_page=manager.get("/orders/"+legacy_order)
    assert legacy_path=="/orders" and "Lỗi dữ liệu" in legacy_page,legacy_path
    old_path,_=staff.post("/cart/checkout",staff.get("/cart")[1],requestId=legacy_args["requestId"],quoteId=legacy_args["requestId"],simulateFailure="false")
    assert old_path=="/cart",old_path
    expect("SELECT COUNT(*) FROM sale_request",1)
    expect("SELECT COUNT(*) FROM stock_receipt",1)
    expect(f"SELECT CAST(quantity_amount AS SIGNED) FROM unique_inventory_item WHERE product_product_id={qp}",4)
    key2=new_id()
    receipt(manager,p,key2,2)
    new_order,args=sale(staff,p,True)
    qnew=safe(new_order)
    expect("SELECT COUNT(*) FROM orders WHERE order_status='COMPLETED'",2)
    expect("SELECT COUNT(*) FROM sale_request WHERE actor_id IS NOT NULL AND quote_id IS NOT NULL AND session_fingerprint IS NOT NULL AND cart_id IS NOT NULL AND cart_revision IS NOT NULL",1)
    expect(f"SELECT resulting_quantity FROM stock_receipt WHERE request_id={safe(key2)}",6)
    expect(f"SELECT COUNT(*) FROM order_line_snapshot WHERE order_id={qorder}",0)
    expect(f"SELECT sku,name,unit_price,quantity,subtotal FROM order_line_snapshot WHERE order_id={qnew}","QA-MIG-001\tSynthetic device\t125000\t1\t125000")
    expect(f"SELECT CAST(quantity_amount AS SIGNED) FROM unique_inventory_item WHERE product_product_id={qp}",5)
    replay_receipt=receipt(manager,p,key2,2)
    assert "Đã xác minh phiếu nhập cũ" in replay_receipt and "Tồn sau phiếu: 6" in replay_receipt
    replay_path,_=staff.post("/cart/checkout",staff.get("/cart")[1],**args)
    assert replay_path=="/orders/"+new_order,replay_path
    expect(f"SELECT CAST(quantity_amount AS SIGNED) FROM unique_inventory_item WHERE product_product_id={qp}",5)
    # Post-catalog edit; snapshots and legacy records remain unchanged.
    manager.post("/manage/products/"+p,manager.get("/products")[1],name="Renamed",brand="QA",price=999999,warranty=12)
    expect(f"SELECT name FROM product WHERE product_id={qp}","Renamed")
    expect(f"SELECT sku,name,unit_price,quantity,subtotal FROM order_line_snapshot WHERE order_id={qnew}","QA-MIG-001\tSynthetic device\t125000\t1\t125000")
    detail_path,detail=manager.get("/orders/"+new_order)
    assert detail_path=="/orders/"+new_order and "QA-MIG-001" in detail and "Synthetic device" in detail and "125.000" in detail and "Renamed" not in detail
    expect("SELECT COUNT(*) FROM sale_request",2)
    expect("SELECT COUNT(*) FROM stock_receipt",2)
    if mode=="manual":
        expect("SELECT COUNT(*) FROM information_schema.table_constraints WHERE table_schema=DATABASE() AND table_name='order_line_snapshot' AND constraint_name IN ('fk_snapshot_line','fk_snapshot_order','ck_snapshot_amount')",3)
    (evidence/"schema-after.txt").write_text("\n\n".join(sql("SHOW CREATE TABLE "+t) for t in ("sale_request","stock_receipt","order_line_snapshot")))
finally: stop(candidate)
# Reopen same database, confirm historical data persists after restart.
again=start(candidate_jar,"restart-app","validate")
try:
    expect("SELECT COUNT(*) FROM orders WHERE order_status='COMPLETED'",2)
    expect("SELECT COUNT(*) FROM order_line_snapshot",1)
    expect(f"SELECT CAST(quantity_amount AS SIGNED) FROM unique_inventory_item WHERE product_product_id={qp}",5)
    assert sql(f"SELECT id,actor,order_id,quote_fingerprint,request_id FROM sale_request WHERE order_id={qorder}")==legacy_sale
    path,detail=Client("quanly").get("/orders/"+new_order)
    assert path=="/orders/"+new_order and "QA-MIG-001" in detail and "125.000" in detail
finally: stop(again)
print("MYSQL MIGRATION",mode,"PASS")
