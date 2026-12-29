# Demo data scenario

On an isolated empty QA database, start with mysql,demo profiles. Sign in as manager (`quanly`) using your locally configured password. Create MH-A (Cáp sạc A, MobileHub, 100000 VND, 12 months) and MH-B (Ốp lưng B, MobileHub, 50000 VND, 6 months). Replenish 5 A and 4 B. Sign in as staff (`nhanvien`), sell 2 A and 1 B for 250000 VND. Verify remaining stock A=3 and B=3 and historical order prices after changing A's price. Do not repeat on an existing database without checking existing SKUs. This is a manual seed scenario, not an executable SQL seed.
