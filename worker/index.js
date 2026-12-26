<!doctype html>
<html lang="ru">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<meta http-equiv="Content-Security-Policy" content="default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; img-src 'self' data: https://novavpnfree.github.io; font-src 'self'; connect-src 'self' https:; manifest-src 'self'; base-uri 'none'; form-action 'none'; object-src 'none'">
<meta name="referrer" content="no-referrer">
<meta name="theme-color" content="#090711">
<meta name="description" content="NOVA WARP GENERATOR — создай конфигурацию Cloudflare WARP в несколько нажатий.">
<meta property="og:type" content="website">
<meta property="og:site_name" content="NOVA WARP GENERATOR">
<meta property="og:title" content="NOVA WARP GENERATOR">
<meta property="og:description" content="Создай конфигурацию Cloudflare WARP в несколько нажатий.">
<meta property="og:url" content="https://novavpnfree.github.io/NOVA-WARP-GENERATOR/">
<meta property="og:image" content="https://novavpnfree.github.io/NOVA-WARP-GENERATOR/%D0%A1%D0%BD%D0%B8%D0%BC%D0%BE%D0%BA%20%D1%8D%D0%BA%D1%80%D0%B0%D0%BD%D0%B0%202026-12-26%20211703.png">
<meta property="og:image:secure_url" content="https://novavpnfree.github.io/NOVA-WARP-GENERATOR/%D0%A1%D0%BD%D0%B8%D0%BC%D0%BE%D0%BA%20%D1%8D%D0%BA%D1%80%D0%B0%D0%BD%D0%B0%202026-12-26%20211703.png">
<meta property="og:image:type" content="image/png">
<meta property="og:image:alt" content="NOVA WARP GENERATOR — preview image">
<meta property="og:locale" content="ru_RU">
<meta name="twitter:card" content="summary_large_image">
<meta name="twitter:title" content="NOVA WARP GENERATOR">
<meta name="twitter:description" content="Создай конфигурацию Cloudflare WARP в несколько нажатий.">
<meta name="twitter:image" content="https://novavpnfree.github.io/NOVA-WARP-GENERATOR/%D0%A1%D0%BD%D0%B8%D0%BC%D0%BE%D0%BA%20%D1%8D%D0%BA%D1%80%D0%B0%D0%BD%D0%B0%202026-12-26%20211703.png">
<meta name="color-scheme" content="dark">
<link rel="icon" href="./favicon.svg" type="image/svg+xml">
<link rel="manifest" href="./manifest.webmanifest">
<title>NOVA WARP GENERATOR</title>
<style>
:root{color-scheme:dark;--bg:#090711;--panel:rgba(25,19,40,.88);--panel2:#100d1b;--line:rgba(199,164,255,.17);--text:#f8f4ff;--muted:#a69bb8;--purple:#b18aff;--pink:#efa7ff;--green:#7ce7b5;--red:#ff8b9e;--amber:#f1ca88}
*{box-sizing:border-box}
html{scroll-behavior:smooth}
body{margin:0;min-height:100vh;background:radial-gradient(ellipse at 8% -12%,#40245f 0,transparent 38%),radial-gradient(ellipse at 100% 25%,#291744 0,transparent 33%),var(--bg);color:var(--text);font:15px/1.55 Inter,ui-sans-serif,system-ui,-apple-system,"Segoe UI",sans-serif}
body:before{content:"";position:fixed;inset:0;pointer-events:none;opacity:.09;background-image:linear-gradient(#fff 1px,transparent 1px),linear-gradient(90deg,#fff 1px,transparent 1px);background-size:48px 48px;mask-image:linear-gradient(#000,transparent 78%)}
button,input,select,textarea{font:inherit}
a{color:#cfb4ff;text-decoration:none}
a:hover{color:#fff}
button:focus-visible,a:focus-visible,input:focus-visible,select:focus-visible{outline:2px solid #c8a6ff;outline-offset:3px}
.shell{width:min(1160px,calc(100% - 34px));margin:auto;position:relative;z-index:1;padding:20px 0 34px}
.top{display:flex;align-items:center;justify-content:space-between;gap:14px;margin-bottom:42px}
.brand{display:flex;align-items:center;gap:11px;font-size:13px;font-weight:950;letter-spacing:.15em}
.logo{width:44px;height:44px;border-radius:15px;display:grid;place-items:center;background:linear-gradient(145deg,#ecd9ff,#ad7cff 58%,#7145c6);box-shadow:0 8px 28px #a879ff55;color:#1a0e2a}
.logo svg{width:25px;height:25px}
.brand small{display:block;color:#978aa9;font-size:9px;letter-spacing:.27em}
.top-right{display:flex;align-items:center;gap:9px;flex-wrap:wrap;justify-content:flex-end}
.status-pill,.top-link{border:1px solid var(--line);border-radius:99px;padding:8px 12px;background:#ffffff08;color:#cfc2e7;font-size:10px;white-space:nowrap}
.status-dot{display:inline-block;width:7px;height:7px;background:var(--amber);border-radius:50%;margin-right:7px;box-shadow:0 0 10px currentColor}
.status-pill.ready .status-dot{background:var(--green)}
.top-link:hover{border-color:#b18aff77;background:#b18aff12}
.hero{text-align:center;max-width:820px;margin:0 auto 30px}
.eyebrow{display:inline-flex;align-items:center;gap:8px;color:#c6a6ff;text-transform:uppercase;letter-spacing:.22em;font-size:10px;font-weight:900}
.eyebrow:before,.eyebrow:after{content:"";width:22px;height:1px;background:#b18aff77}
.hero h1{font-size:clamp(38px,7vw,76px);line-height:.96;letter-spacing:-.07em;margin:16px 0 14px;background:linear-gradient(100deg,#fff 10%,#e7d7ff 48%,#b18aff 78%,#f0a8ff);background-clip:text;-webkit-background-clip:text;color:transparent}
.hero p{max-width:640px;color:var(--muted);margin:0 auto;font-size:13px}
.tags{display:flex;justify-content:center;gap:8px;flex-wrap:wrap;margin-top:17px}
.tags span{padding:6px 10px;border:1px solid var(--line);border-radius:99px;background:#ffffff07;color:#cbbde0;font-size:10px}
.layout{display:grid;grid-template-columns:minmax(0,1.12fr) minmax(300px,.82fr);gap:17px;align-items:start}
.card{background:linear-gradient(145deg,rgba(31,24,49,.94),rgba(15,12,25,.94));border:1px solid var(--line);border-radius:23px;padding:21px;box-shadow:0 22px 65px #0006;backdrop-filter:blur(15px)}
.card+.card{margin-top:15px}
.card-head{display:flex;align-items:flex-start;justify-content:space-between;gap:12px;margin-bottom:18px}
.card h2{font-size:17px;line-height:1.25;margin:0}
.sub{font-size:11px;color:var(--muted);margin:5px 0 0}
.mini{color:#d4baff;font-size:9px;letter-spacing:.14em;border:1px solid #b18aff43;border-radius:99px;padding:5px 8px;white-space:nowrap}
.grid{display:grid;grid-template-columns:1fr 1fr;gap:12px}
.field label{display:block;font-size:11px;color:#ded3ec;font-weight:800;margin:0 0 7px}
.field select,.field input{width:100%;min-width:0;background:#100d1a;color:#f6f0ff;border:1px solid #ffffff1b;border-radius:12px;padding:11px 12px;min-height:44px;outline:none}
.field select:focus,.field input:focus{border-color:#b18aff;box-shadow:0 0 0 3px #a879ff18}
.field small{display:block;color:#887e99;font-size:10px;margin-top:5px}
.options{margin-top:15px;padding:14px;border:1px solid #ffffff12;border-radius:16px;background:#ffffff04}
.options-title{font-size:11px;font-weight:850;color:#e8ddf5;margin-bottom:11px}
.terms{display:flex;gap:9px;align-items:flex-start;color:#aaa1bc;font-size:11px;margin-top:16px}
.terms input{accent-color:#a879ff;margin:3px 0 0;flex:0 0 auto}
.terms a{text-decoration:underline;text-underline-offset:2px}
.primary{width:100%;border:0;border-radius:15px;padding:15px 18px;margin-top:17px;background:linear-gradient(105deg,#dbc4ff,#ad82ff 55%,#e9a6ff);color:#1b102b;font-size:14px;font-weight:950;cursor:pointer;box-shadow:0 10px 28px #9b68ee3c;transition:transform .16s,filter .16s}
.primary:hover{transform:translateY(-1px);filter:brightness(1.07)}
.primary:disabled{opacity:.58;cursor:wait;transform:none}
.spinner{width:15px;height:15px;border:2px solid #2a1943;border-right-color:transparent;border-radius:50%;display:inline-block;vertical-align:-3px;margin-right:8px;animation:spin .8s linear infinite}
@keyframes spin{to{transform:rotate(360deg)}}
.tip{padding:12px 13px;border:1px solid #e6b56b2b;border-radius:13px;background:#e6b56b0b;color:#c9bda9;font-size:10px;margin-top:13px}
.tip strong{color:#f3d4a3}
.msg{display:none;margin-top:12px;border-radius:12px;padding:11px 12px;font-size:11px;line-height:1.5}
.msg.show{display:block}
.msg.error{color:#ffbac5;border:1px solid #ff849844;background:#ff84980c}
.msg.ok{color:#9aebc5;border:1px solid #71e6b244;background:#71e6b20c}
.msg.info{color:#d2bef9;border:1px solid #aa83f744;background:#aa83f70c}
.result{display:none;margin-top:17px;border:1px solid #83e2b33b;background:#70e5b20b;border-radius:17px;padding:14px}
.result.show{display:block}
.result-title{font-size:13px;font-weight:900;color:#a6f0cb}
.meta{font-size:10px;color:#9eafaa;margin:3px 0 9px}
.output{width:100%;min-height:220px;resize:vertical;border:1px solid #ffffff18;border-radius:12px;background:#090711;color:#e8dcff;padding:12px;font:11px/1.6 ui-monospace,SFMono-Regular,Consolas,monospace}
.actions{display:flex;gap:8px;flex-wrap:wrap;margin-top:10px}
.btn{flex:1 1 115px;border:1px solid var(--line);border-radius:12px;background:#ffffff09;color:#e9dfff;padding:10px 12px;font-size:11px;font-weight:850;cursor:pointer}
.btn:hover{background:#a879ff1d;border-color:#a879ff70}
.btn.purple{border-color:#b993ff66;background:#a879ff1b;color:#e8d9ff}
.btn:disabled{opacity:.5;cursor:not-allowed}
.result-warning{font-size:10px;color:#d5b9a0;margin-top:9px}
.side{display:grid;gap:15px}
.step{display:flex;gap:11px;padding:10px 0;border-bottom:1px solid #ffffff0d}
.step:last-child{border:0;padding-bottom:0}
.num{width:27px;height:27px;display:grid;place-items:center;border:1px solid #b18aff49;border-radius:9px;color:#d2b5ff;font-size:10px;font-weight:900;flex:0 0 auto;background:#a879ff12}
.step b{display:block;font-size:11px}
.step small{display:block;color:var(--muted);font-size:10px;margin-top:3px}
.stats{display:grid;grid-template-columns:1fr 1fr;gap:9px;margin-top:13px}
.stat{padding:11px;border:1px solid #ffffff12;border-radius:13px;background:#ffffff05}
.stat b{display:block;font-size:17px}
.stat span{font-size:9px;color:var(--muted)}
.api-box{margin-top:12px;border:1px solid #a879ff39;border-radius:15px;padding:13px;background:#a879ff0b}
.api-box h3{margin:0 0 5px;font-size:12px}
.api-box p{font-size:10px;color:var(--muted);margin:0 0 10px}
.api-box .field input{font-size:11px}
.api-actions{display:flex;gap:7px;margin-top:9px;flex-wrap:wrap}
.api-actions .btn{flex:1 1 95px}
.api-state{display:flex;align-items:flex-start;gap:8px;padding:10px;border:1px solid #ffffff12;border-radius:12px;background:#ffffff05;margin-top:10px;color:#bdb1d0;font-size:10px}
.api-state .status-dot{flex:0 0 auto;margin-top:4px}
.fine{font-size:10px;color:#8d849d;line-height:1.6;margin-top:12px}
.source{display:flex;align-items:center;justify-content:space-between;gap:10px;padding:10px;border:1px solid #ffffff12;border-radius:12px;background:#ffffff04;margin-top:9px}
.source b{font-size:11px}
.source small{display:block;color:var(--muted);font-size:9px}
.source a{font-size:10px;font-weight:850;white-space:nowrap}
.footer{display:flex;justify-content:space-between;gap:14px;flex-wrap:wrap;border-top:1px solid #ffffff10;padding-top:16px;margin-top:26px;color:#746c82;font-size:10px}
@media(max-width:850px){.layout{grid-template-columns:1fr}.side{grid-template-columns:1fr 1fr}.side .card:last-child{grid-column:1/-1}}
@media(max-width:560px){.shell{width:calc(100% - 22px);padding-top:13px}.top{margin-bottom:32px}.brand{font-size:11px}.logo{width:40px;height:40px;border-radius:13px}.status-pill{font-size:9px;padding:7px 9px}.top-link{display:none}.hero h1{font-size:43px}.hero p{font-size:12px}.card{padding:16px;border-radius:19px}.grid{gap:9px}.field select,.field input{padding:10px;font-size:12px}.side{grid-template-columns:1fr}.side .card:last-child{grid-column:auto}.output{min-height:205px}.footer{justify-content:center;text-align:center}}
@media(prefers-reduced-motion:reduce){*,*:before,*:after{scroll-behavior:auto!important;animation-duration:.01ms!important;transition-duration:.01ms!important}}

/* NOVA liquid-glass motion layer */
body{background-color:#080611;background-image:radial-gradient(ellipse at 10% -10%,rgba(117,67,180,.42),transparent 38%),radial-gradient(ellipse at 96% 22%,rgba(86,48,142,.32),transparent 34%),radial-gradient(ellipse at 48% 110%,rgba(74,42,132,.22),transparent 44%),linear-gradient(145deg,#080611,#100a1b 52%,#080611);background-size:150% 150%;animation:ambientDrift 24s ease-in-out infinite alternate}
body:after{content:"";position:fixed;z-index:0;inset:-18%;pointer-events:none;opacity:.42;filter:blur(76px);background:radial-gradient(ellipse at 28% 28%,rgba(180,125,255,.34),transparent 25%),radial-gradient(ellipse at 76% 63%,rgba(89,115,255,.2),transparent 24%),radial-gradient(ellipse at 56% 88%,rgba(235,142,255,.16),transparent 20%);animation:orbFloat 26s ease-in-out infinite alternate}
.card{position:relative;isolation:isolate;overflow:hidden;background:linear-gradient(142deg,rgba(55,42,78,.54),rgba(20,16,34,.70) 46%,rgba(15,12,26,.78));border:1px solid rgba(224,202,255,.19);box-shadow:inset 0 1px 0 rgba(255,255,255,.09),0 22px 70px rgba(0,0,0,.42),0 0 36px rgba(145,99,224,.075);backdrop-filter:blur(26px) saturate(155%);-webkit-backdrop-filter:blur(26px) saturate(155%);transition:border-color .28s,transform .28s,box-shadow .28s}
.card:before{content:"";position:absolute;z-index:-1;inset:0;pointer-events:none;background:linear-gradient(112deg,transparent 4%,rgba(255,255,255,.055) 23%,transparent 42%),radial-gradient(ellipse at 12% 0%,rgba(209,174,255,.13),transparent 42%);opacity:.8}
.card:hover{border-color:rgba(210,178,255,.34);box-shadow:inset 0 1px 0 rgba(255,255,255,.12),0 28px 82px rgba(0,0,0,.48),0 0 42px rgba(145,99,224,.12)}
.logo{box-shadow:0 8px 28px #a879ff55,0 0 24px rgba(191,147,255,.24);animation:logoBreathe 5s ease-in-out infinite}
.hero h1{text-shadow:0 0 42px rgba(180,134,255,.19);background-size:180% auto;animation:titleGlow 9s ease-in-out infinite alternate}
.tags span,.status-pill,.top-link,.mini{backdrop-filter:blur(12px);-webkit-backdrop-filter:blur(12px)}
.primary{position:relative;overflow:hidden;isolation:isolate;background:linear-gradient(105deg,#eadbff,#b18aff 46%,#e6a4ff);background-size:200% 100%;box-shadow:0 12px 32px rgba(157,103,235,.25),inset 0 1px 0 rgba(255,255,255,.55);animation:buttonSheen 8s ease-in-out infinite}
.primary:after{content:"";position:absolute;z-index:-1;top:-80%;left:-42%;width:30%;height:260%;transform:rotate(24deg);background:linear-gradient(90deg,transparent,rgba(255,255,255,.48),transparent);animation:buttonSweep 6.5s ease-in-out infinite}
.btn,.api-state,.options,.result,.source,.stat{backdrop-filter:blur(15px);-webkit-backdrop-filter:blur(15px)}
.step .num{box-shadow:0 0 18px rgba(171,125,255,.13)}
.result.show{animation:resultAppear .45s cubic-bezier(.2,.8,.2,1) both}
@keyframes ambientDrift{0%{background-position:0% 20%}100%{background-position:100% 80%}}
@keyframes orbFloat{0%{transform:translate3d(-2%,1%,0) scale(.96)}100%{transform:translate3d(3%,-2%,0) scale(1.06)}}
@keyframes logoBreathe{0%,100%{filter:saturate(1);transform:translateY(0)}50%{filter:saturate(1.18);transform:translateY(-2px)}}
@keyframes titleGlow{0%{background-position:0% 50%}100%{background-position:100% 50%}}
@keyframes buttonSheen{0%,100%{background-position:0% 50%}50%{background-position:100% 50%}}
@keyframes buttonSweep{0%,68%{left:-45%;opacity:0}78%{opacity:.9}100%{left:125%;opacity:0}}
@keyframes resultAppear{from{opacity:0;transform:translateY(12px) scale(.99)}to{opacity:1;transform:translateY(0) scale(1)}}
@media(hover:hover){.card:hover{transform:translateY(-2px)}}
@media(prefers-reduced-motion:reduce){body,body:after,.logo,.hero h1,.primary,.primary:after{animation:none!important}.card,.primary{transition:none!important}}


/* NOVA WINTER 2027 — visible lightweight holiday effects */
body{background-color:#080611;background-image:radial-gradient(ellipse at 12% 0%,rgba(90,72,153,.42),transparent 37%),radial-gradient(ellipse at 90% 28%,rgba(54,115,157,.23),transparent 33%),radial-gradient(ellipse at 50% 100%,rgba(108,53,139,.28),transparent 42%),linear-gradient(145deg,#080a18,#100b20 55%,#08131c);background-size:160% 160%;animation:winterAurora 20s ease-in-out infinite alternate}
body:after{content:"";position:fixed;z-index:0;inset:-15%;pointer-events:none;opacity:.35;filter:blur(70px);background:radial-gradient(ellipse at 24% 24%,rgba(155,184,255,.34),transparent 24%),radial-gradient(ellipse at 78% 46%,rgba(112,227,221,.20),transparent 24%),radial-gradient(ellipse at 54% 84%,rgba(202,143,255,.21),transparent 24%);animation:auroraFloat 18s ease-in-out infinite alternate}
.shell{z-index:1}
.snowfall{position:fixed;inset:0;z-index:8;overflow:hidden;pointer-events:none}
.snowfall span{position:absolute;top:-12vh;left:var(--x);font-size:var(--s);color:rgba(239,247,255,.8);text-shadow:0 0 12px rgba(177,213,255,.75);opacity:0;animation:snowDrop var(--t) linear var(--d) infinite;will-change:transform}
.snowfall span:nth-child(1){--x:4%;--s:17px;--t:13s;--d:-8s}
.snowfall span:nth-child(2){--x:11%;--s:11px;--t:17s;--d:-3s}
.snowfall span:nth-child(3){--x:18%;--s:20px;--t:19s;--d:-12s}
.snowfall span:nth-child(4){--x:26%;--s:13px;--t:15s;--d:-6s}
.snowfall span:nth-child(5){--x:34%;--s:16px;--t:18s;--d:-1s}
.snowfall span:nth-child(6){--x:42%;--s:10px;--t:14s;--d:-10s}
.snowfall span:nth-child(7){--x:51%;--s:18px;--t:20s;--d:-4s}
.snowfall span:nth-child(8){--x:59%;--s:12px;--t:16s;--d:-13s}
.snowfall span:nth-child(9){--x:67%;--s:19px;--t:21s;--d:-7s}
.snowfall span:nth-child(10){--x:75%;--s:13px;--t:15s;--d:-2s}
.snowfall span:nth-child(11){--x:83%;--s:17px;--t:18s;--d:-11s}
.snowfall span:nth-child(12){--x:91%;--s:12px;--t:14s;--d:-5s}
.snowfall span:nth-child(13){--x:97%;--s:16px;--t:22s;--d:-15s}
.snowfall span:nth-child(14){--x:30%;--s:9px;--t:12s;--d:-9s}
.snowfall span:nth-child(15){--x:71%;--s:10px;--t:17s;--d:-14s}
.snowfall span:nth-child(16){--x:47%;--s:14px;--t:19s;--d:-16s}
@keyframes snowDrop{0%{transform:translate3d(0,-10vh,0) rotate(0);opacity:0}8%{opacity:.8}55%{transform:translate3d(28px,55vh,0) rotate(180deg);opacity:.75}92%{opacity:.5}100%{transform:translate3d(-22px,115vh,0) rotate(360deg);opacity:0}}
.holiday-garland{position:absolute;top:0;left:0;right:0;height:14px;z-index:2;pointer-events:none;display:flex;justify-content:space-around;align-items:flex-start;border-top:1px solid rgba(191,218,255,.22);border-radius:50% 50% 0 0}
.holiday-garland:before{content:"";position:absolute;top:-1px;left:0;right:0;height:20px;border-bottom:1px solid rgba(189,213,244,.26);border-radius:0 0 50% 50%}
.holiday-garland i{width:7px;height:11px;margin-top:7px;border-radius:50% 50% 45% 45%;background:#c7edff;box-shadow:0 0 9px #a6dcff,0 0 19px rgba(143,202,255,.7);animation:garlandGlow 2.4s ease-in-out infinite alternate}
.holiday-garland i:nth-child(3n){background:#f2c1ff;box-shadow:0 0 9px #e2aaff,0 0 18px #d19aff;animation-delay:-.8s}
.holiday-garland i:nth-child(3n+1){background:#b7f5d9;box-shadow:0 0 9px #9df1c9,0 0 18px #82dfb3;animation-delay:-1.4s}
.card{background:linear-gradient(145deg,rgba(42,47,73,.74),rgba(18,23,41,.74) 50%,rgba(24,15,42,.76));border:1px solid rgba(218,232,255,.22);box-shadow:inset 0 1px 0 rgba(255,255,255,.14),0 24px 70px rgba(0,0,0,.38),0 0 34px rgba(141,189,255,.09);backdrop-filter:blur(28px) saturate(165%);-webkit-backdrop-filter:blur(28px) saturate(165%)}
.card:before{background:linear-gradient(118deg,transparent 6%,rgba(255,255,255,.09) 24%,transparent 43%),radial-gradient(ellipse at 12% 0%,rgba(197,225,255,.18),transparent 44%)}
.hero h1{background-image:linear-gradient(100deg,#fff 8%,#cce7ff 36%,#dfc4ff 68%,#c0ffe9);background-size:200% auto;animation:winterTitle 7s ease-in-out infinite alternate;text-shadow:0 0 34px rgba(169,218,255,.22)}
.eyebrow{color:#cce6ff;text-shadow:0 0 15px rgba(146,200,255,.32)}
.primary{background:linear-gradient(105deg,#e9f6ff,#c2d7ff 38%,#d7bbff 72%,#c4ffeb);background-size:220% 100%;box-shadow:0 12px 32px rgba(135,177,255,.25),inset 0 1px 0 rgba(255,255,255,.75);animation:winterButton 7s ease-in-out infinite}
.primary:after{content:"";position:absolute;z-index:-1;top:-80%;left:-48%;width:28%;height:260%;transform:rotate(24deg);background:linear-gradient(90deg,transparent,rgba(255,255,255,.7),transparent);animation:winterSweep 5.8s ease-in-out infinite}
.status-pill.ready .status-dot{box-shadow:0 0 9px #83efc4}
.options,.api-box,.stat,.source,.api-state,.result{background:rgba(223,235,255,.045);border-color:rgba(205,224,255,.17)}
@keyframes winterAurora{0%{background-position:0% 20%}100%{background-position:100% 80%}}
@keyframes auroraFloat{0%{transform:translate3d(-2%,1%,0) scale(.94)}100%{transform:translate3d(3%,-2%,0) scale(1.06)}}
@keyframes winterTitle{0%{background-position:0% 50%}100%{background-position:100% 50%}}
@keyframes winterButton{0%,100%{background-position:0% 50%}50%{background-position:100% 50%}}
@keyframes winterSweep{0%,70%{left:-48%;opacity:0}80%{opacity:1}100%{left:130%;opacity:0}}
@keyframes garlandGlow{from{opacity:.48;filter:brightness(.8)}to{opacity:1;filter:brightness(1.5)}}
@media(max-width:560px){.snowfall span:nth-child(n+10){display:none}.holiday-garland i{width:5px;height:8px}.card{backdrop-filter:blur(18px) saturate(150%);-webkit-backdrop-filter:blur(18px) saturate(150%)}}
@media(prefers-reduced-motion:reduce){body,body:after,.snowfall span,.holiday-garland i,.hero h1,.primary,.primary:after{animation:none!important}.snowfall{display:none}}


/* NOVA 2.0 — glass workflow, compact history and accessible preview */
.flow-steps{display:flex;align-items:center;gap:7px;margin:0 0 16px;padding:12px;border:1px solid rgba(222,233,255,.14);border-radius:16px;background:rgba(255,255,255,.035)}
.flow-step{display:flex;align-items:center;gap:7px;min-width:0;color:#8f8ba6;font-size:10px;white-space:nowrap}
.flow-step span{width:25px;height:25px;display:grid;place-items:center;border-radius:9px;border:1px solid rgba(205,219,255,.17);font-size:9px;font-weight:900}
.flow-step b{font-weight:800}
.flow-step.active{color:#e6e1ff}
.flow-step.active span{color:#171129;background:linear-gradient(145deg,#e6d8ff,#a9cfff);border-color:transparent;box-shadow:0 0 20px rgba(171,191,255,.28)}
.flow-step.done span{background:linear-gradient(145deg,#a8f4d5,#8fc7ff);color:#101a22}
.flow-line{height:1px;flex:1;min-width:10px;background:linear-gradient(90deg,rgba(174,158,255,.5),rgba(160,208,255,.18))}
.profile-summary{display:flex;align-items:center;gap:11px;margin:0 0 17px;padding:12px 13px;border-radius:15px;border:1px solid rgba(206,223,255,.18);background:linear-gradient(110deg,rgba(177,149,255,.11),rgba(153,217,255,.055));box-shadow:inset 0 1px 0 rgba(255,255,255,.08)}
.profile-icon{width:34px;height:34px;display:grid;place-items:center;border-radius:11px;background:linear-gradient(145deg,#d9c5ff,#9acaff);color:#1d1730;font-size:18px}
.profile-summary b{display:block;font-size:11px}
.profile-summary small{display:block;color:var(--muted);font-size:9px;margin-top:2px}
.profile-tag{margin-left:auto;font-size:9px;letter-spacing:.12em;color:#d4c9ff;border:1px solid rgba(195,174,255,.25);border-radius:99px;padding:5px 8px}
.compat-note{display:flex;gap:10px;align-items:flex-start;margin-top:14px;padding:12px 13px;border:1px solid rgba(190,209,255,.16);border-radius:14px;background:rgba(255,255,255,.035)}
.compat-mark{width:20px;height:20px;display:grid;place-items:center;flex:0 0 auto;border-radius:50%;background:rgba(178,197,255,.16);color:#d6dfff;font-size:12px;font-weight:900}
.compat-note b{font-size:11px}
.compat-note p{margin:4px 0 0;font-size:10px;line-height:1.55;color:var(--muted)}
.connect-check{margin-top:13px;padding-top:12px;border-top:1px solid rgba(220,231,255,.12)}
.connect-check>b{font-size:11px}
.connect-feedback{display:none;margin-top:9px;padding:10px 11px;border:1px solid rgba(183,211,255,.16);border-radius:11px;background:rgba(255,255,255,.035);color:#c9c5db;font-size:10px;line-height:1.55}
.connect-feedback.show{display:block;animation:resultAppear .28s ease both}
.history-list{display:grid;gap:8px}
.history-item{display:flex;align-items:center;gap:9px;width:100%;padding:10px;border:1px solid rgba(215,225,255,.12);border-radius:12px;background:rgba(255,255,255,.035);color:var(--text);text-align:left;cursor:pointer}
.history-item:hover{border-color:rgba(190,166,255,.35);background:rgba(177,138,255,.08)}
.history-icon{width:28px;height:28px;display:grid;place-items:center;border-radius:9px;background:rgba(164,184,255,.12);color:#cfc5ff;flex:0 0 auto}
.history-item b{display:block;font-size:10px}
.history-item small{display:block;color:var(--muted);font-size:9px;margin-top:2px}
.history-empty{padding:15px 10px;border:1px dashed rgba(215,225,255,.15);border-radius:12px;color:var(--muted);font-size:10px;text-align:center}
.history-clear{margin-top:10px;width:100%;flex:auto}
.result.show{border-color:rgba(139,235,199,.32);box-shadow:0 16px 48px rgba(25,92,79,.12),inset 0 1px 0 rgba(255,255,255,.09)}
.output{min-height:205px}
@media(max-width:560px){.flow-steps{gap:5px;padding:9px}.flow-step{gap:5px;font-size:9px}.flow-step span{width:22px;height:22px}.profile-summary{padding:10px}.history-card{grid-column:auto!important}}


/* NOVA HOLIDAY 2027 — frosty liquid-glass experience */
:root{--bg:#080611;--red:#ff5a7a;--gold:#ffd86b;--green:#5fe3a1;--ice:#cde8ff;--lilac:#b18aff;--line:rgba(255,224,170,.24)}
body{background-color:var(--bg);background-image:radial-gradient(ellipse at 9% 8%,rgba(255,90,122,.18),transparent 30%),radial-gradient(ellipse at 89% 13%,rgba(255,216,107,.15),transparent 28%),radial-gradient(ellipse at 80% 88%,rgba(95,227,161,.12),transparent 27%),radial-gradient(ellipse at 18% 82%,rgba(177,138,255,.16),transparent 32%),radial-gradient(ellipse at 52% 46%,rgba(205,232,255,.055),transparent 45%);background-size:160% 160%;animation:holidayAurora 20s ease-in-out infinite alternate}
body:before{opacity:.035}
body:after{z-index:0;inset:-24%;opacity:.54;filter:blur(82px);background:radial-gradient(ellipse at 22% 25%,rgba(255,90,122,.26),transparent 24%),radial-gradient(ellipse at 74% 28%,rgba(255,216,107,.19),transparent 22%),radial-gradient(ellipse at 65% 76%,rgba(95,227,161,.19),transparent 25%),radial-gradient(ellipse at 32% 75%,rgba(177,138,255,.23),transparent 25%);animation:holidayBlobs 24s ease-in-out infinite alternate}
.shell{z-index:2}
.brand .logo{background:linear-gradient(145deg,#fff0ae 0%,#ffd86b 36%,#ff8a83 70%,#ff5a7a 100%);color:#29101f;box-shadow:0 8px 26px rgba(255,90,122,.25),0 0 28px rgba(255,216,107,.2);animation:holidayLogo 5s ease-in-out infinite}
.brand{color:#fff4e9}.brand small{color:#d3bdd5}
.hero h1{background-image:linear-gradient(100deg,#fff 5%,var(--ice) 26%,var(--gold) 47%,#ff9cba 68%,#adffdb 91%);background-size:220% auto;animation:holidayTitle 9s ease-in-out infinite alternate;text-shadow:0 0 32px rgba(205,232,255,.22)}
.eyebrow{color:var(--gold);text-shadow:0 0 16px rgba(255,216,107,.28)}.hero p{color:#c9c0d2}
.tags span,.status-pill,.top-link,.mini{border-color:rgba(255,224,170,.2);background:linear-gradient(145deg,rgba(255,255,255,.075),rgba(255,255,255,.025));color:#f3e9f1}
.card{position:relative;isolation:isolate;overflow:hidden;background:linear-gradient(145deg,rgba(58,46,74,.58),rgba(22,26,44,.68));border:1px solid rgba(255,224,170,.24);border-radius:24px;box-shadow:inset 0 1px 0 rgba(255,255,255,.15),inset 0 -18px 36px rgba(0,0,0,.12),0 22px 66px rgba(0,0,0,.4),0 0 30px rgba(255,90,122,.075),0 0 36px rgba(255,216,107,.055)}
.card:before{content:"";position:absolute;inset:0;z-index:0;pointer-events:none;border-radius:inherit;background:radial-gradient(ellipse at 0% 0%,rgba(255,255,255,.22),transparent 36%),linear-gradient(118deg,transparent 12%,rgba(255,255,255,.065) 27%,transparent 43%),linear-gradient(180deg,rgba(255,255,255,.045),transparent 22%);opacity:.95}
.card:after{content:"";position:absolute;inset:0;z-index:0;pointer-events:none;border-radius:inherit;padding:1px;background:linear-gradient(135deg,rgba(255,244,210,.65),rgba(255,90,122,.14) 34%,rgba(177,138,255,.25) 66%,rgba(95,227,161,.2));-webkit-mask:linear-gradient(#fff 0 0) content-box,linear-gradient(#fff 0 0);-webkit-mask-composite:xor;mask-composite:exclude}
.card>*{position:relative;z-index:1}.card .card-head{position:relative}.card .card-head:before{content:"";position:absolute;left:-14px;right:20%;top:-22px;height:22px;pointer-events:none;background:radial-gradient(ellipse at 20% 0%,rgba(255,255,255,.6),rgba(220,235,255,.2) 36%,transparent 73%);filter:blur(2px);opacity:.48}
.card h2{color:#fff7ef}.sub,.field small,.compat-note p,.fine{color:#c2b8ca}
.options,.api-box,.stat,.source,.api-state,.result,.flow-steps,.profile-summary,.compat-note{background:linear-gradient(145deg,rgba(255,255,255,.075),rgba(255,255,255,.025));border-color:rgba(255,224,170,.17)}
.profile-icon{background:linear-gradient(145deg,#fff0bb,#ff8c9e 55%,#b18aff);color:#281426}.profile-tag,.mini{color:#ffe9a4;border-color:rgba(255,216,107,.25)}
.flow-step.active span{background:linear-gradient(145deg,#fff0ad,#ff9db5);color:#2b1426}.flow-step.done span{background:linear-gradient(145deg,#a8f4d5,#cde8ff);color:#102027}
.field select,.field input,.output{border-color:rgba(255,224,170,.2);background:rgba(8,6,17,.62);color:#fff8f4;transition:transform .24s cubic-bezier(.34,1.56,.64,1),border-color .2s,box-shadow .2s}
.field select:focus,.field input:focus,.output:focus{outline:none;transform:translateY(-1px);border-color:rgba(255,216,107,.8);box-shadow:0 0 0 3px rgba(255,216,107,.15),0 0 22px rgba(255,216,107,.13)}
button,a{-webkit-tap-highlight-color:transparent}button{transition:transform .28s cubic-bezier(.34,1.56,.64,1),filter .2s,box-shadow .2s}
.btn,.history-item{border-color:rgba(255,224,170,.2);background:linear-gradient(145deg,rgba(255,255,255,.09),rgba(255,255,255,.035));color:#fff6ec;position:relative;overflow:hidden}
.btn:hover,.history-item:hover{transform:translateY(-2px) scale(1.01);border-color:rgba(255,216,107,.48);background:rgba(255,216,107,.09)}
.btn:active,.history-item:active{transform:scale(.97);transition-duration:.12s}
.primary{position:relative;isolation:isolate;overflow:hidden;color:#29101e;background:linear-gradient(105deg,#ffd86b 0%,#ff9c79 34%,#ff5a7a 62%,#5fe3a1 100%);background-size:240% 100%;box-shadow:0 12px 34px rgba(255,90,122,.21),0 0 28px rgba(255,216,107,.16),inset 0 1px 0 rgba(255,255,255,.75);animation:holidayButton 8s ease-in-out infinite;transition:transform .28s cubic-bezier(.34,1.56,.64,1),filter .2s,box-shadow .2s}
.primary:hover{transform:translateY(-2px) scale(1.01);filter:brightness(1.07);box-shadow:0 16px 40px rgba(255,90,122,.24),0 0 30px rgba(255,216,107,.2)}.primary:active{transform:scale(.97);transition-duration:.12s}
.primary:after{content:"";position:absolute;z-index:0;top:-85%;left:-44%;width:27%;height:270%;pointer-events:none;transform:rotate(24deg);background:linear-gradient(90deg,transparent,rgba(255,255,255,.82),transparent);animation:holidaySweep 5.6s ease-in-out infinite}.primary>*{position:relative;z-index:2}
button:focus-visible,a:focus-visible,input:focus-visible,select:focus-visible{outline:2px solid var(--gold);outline-offset:3px;box-shadow:0 0 0 4px rgba(255,216,107,.16)}
.terms input{accent-color:var(--red)}.terms input:focus-visible{outline:2px solid var(--gold);outline-offset:3px}
.logo svg{filter:drop-shadow(0 1px 1px rgba(255,255,255,.4))}
.tip{background:rgba(255,216,107,.075);border-color:rgba(255,216,107,.24);color:#f4dfbd}.tip strong{color:var(--gold)}
.result{background:linear-gradient(145deg,rgba(95,227,161,.09),rgba(22,26,44,.45));border-color:rgba(95,227,161,.28)}.result-title{color:#a8ffd2}
.result.show{animation:holidayResult .48s cubic-bezier(.34,1.56,.64,1) both}.footer{color:#b6a9c1;border-color:rgba(255,224,170,.16)}
.connect-feedback.show{animation:holidayResult .35s cubic-bezier(.34,1.56,.64,1) both}
.snowfall{position:fixed;inset:0;z-index:6;overflow:hidden;pointer-events:none}
.snowfall span{position:absolute;top:-10vh;left:var(--x);font-size:var(--size);color:rgba(235,247,255,.86);text-shadow:0 0 12px rgba(205,232,255,.65);opacity:0;animation:holidaySnow var(--duration) linear var(--delay) infinite;will-change:transform;filter:blur(.5px)}
.snowfall span.depth-mid{filter:blur(1.3px);opacity:.72}.snowfall span.depth-far{filter:blur(2px);opacity:.5}
.holiday-garland{position:fixed;top:0;left:0;right:0;height:24px;z-index:7;pointer-events:none;display:flex;justify-content:space-around;align-items:flex-start}
.holiday-garland:before{content:"";position:absolute;left:0;right:0;top:-6px;height:25px;border-bottom:1px solid rgba(205,232,255,.32);border-radius:0 0 50% 50%;filter:drop-shadow(0 2px 5px rgba(205,232,255,.14))}
.holiday-garland i{position:relative;width:9px;height:13px;margin-top:8px;border-radius:50% 50% 45% 45%;background:var(--ice);box-shadow:0 0 8px var(--ice),0 0 19px rgba(205,232,255,.65);filter:drop-shadow(0 0 7px currentColor);animation:holidayBulb 1.8s ease-in-out infinite alternate;transform-origin:50% 0;will-change:transform}
.holiday-garland i:nth-child(4n+1){background:var(--red);color:var(--red);box-shadow:0 0 9px var(--red),0 0 18px rgba(255,90,122,.6)}
.holiday-garland i:nth-child(4n+2){background:var(--gold);color:var(--gold);box-shadow:0 0 9px var(--gold),0 0 18px rgba(255,216,107,.6)}
.holiday-garland i:nth-child(4n+3){background:var(--green);color:var(--green);box-shadow:0 0 9px var(--green),0 0 18px rgba(95,227,161,.6)}
.holiday-garland i:nth-child(4n){background:var(--ice);color:var(--ice)}
.holiday-atmosphere{position:fixed;inset:0;z-index:1;pointer-events:none;overflow:hidden}.holiday-bokeh{position:absolute;inset:0}
.holiday-bokeh span{position:absolute;font-size:clamp(22px,3vw,42px);opacity:.18;filter:drop-shadow(0 0 12px rgba(255,216,107,.3));animation:bokehDrift 9s ease-in-out infinite alternate;will-change:transform}
.holiday-bokeh span:nth-child(1){top:8%;left:4%}.holiday-bokeh span:nth-child(2){top:13%;right:5%;animation-delay:-2s}.holiday-bokeh span:nth-child(3){bottom:15%;left:5%;animation-delay:-4s}.holiday-bokeh span:nth-child(4){bottom:12%;right:7%;animation-delay:-1s}.holiday-bokeh span:nth-child(5){top:44%;left:1%;animation-delay:-5s}.holiday-bokeh span:nth-child(6){top:50%;right:2%;animation-delay:-3s}
.holiday-tree{position:absolute;width:clamp(90px,12vw,168px);right:1.8%;bottom:4%;opacity:.43;filter:drop-shadow(0 0 20px rgba(95,227,161,.18))}
.holiday-gift{position:absolute;font-size:clamp(26px,3.4vw,42px);opacity:.25;filter:drop-shadow(0 0 14px rgba(255,90,122,.24));animation:bokehDrift 8s ease-in-out infinite alternate}
.holiday-gift.gift-left{left:2%;bottom:5%}.holiday-gift.gift-right{right:18%;top:22%;animation-delay:-3s}.holiday-gift.gift-mid{left:16%;top:58%;font-size:27px;animation-delay:-5s}
.holiday-bauble{position:fixed;z-index:1;width:36px;height:36px;border-radius:50%;pointer-events:none;transform-origin:50% -30px;animation:baubleSwing 4.2s ease-in-out infinite;will-change:transform}
.holiday-bauble:before{content:"";position:absolute;left:16px;top:-17px;width:4px;height:19px;border:1px solid rgba(255,235,190,.5);border-bottom:0;border-radius:4px 4px 0 0}
.holiday-bauble:after{content:"";position:absolute;left:7px;top:5px;width:10px;height:8px;border-radius:50%;background:rgba(255,255,255,.72);filter:blur(1px);transform:rotate(-35deg)}
.holiday-bauble.bauble-red{top:23%;left:5%;background:radial-gradient(circle at 28% 22%,#fff1d0 0%,#ffb0b7 9%,#ff5a7a 42%,#7c153c 100%);box-shadow:0 0 24px rgba(255,90,122,.32)}
.holiday-bauble.bauble-gold{top:31%;right:4%;width:28px;height:28px;background:radial-gradient(circle at 28% 22%,#fff 0%,#fff1b7 12%,#ffd86b 45%,#996027 100%);box-shadow:0 0 22px rgba(255,216,107,.32);animation-delay:-1.2s}
.holiday-bauble.bauble-ice{bottom:21%;left:12%;width:24px;height:24px;background:radial-gradient(circle at 28% 22%,#fff 0%,#e6f8ff 12%,#9bdcff 45%,#4c5e9b 100%);box-shadow:0 0 20px rgba(205,232,255,.27);animation-delay:-2.1s}
.holiday-confetti{position:fixed;inset:0;z-index:12;pointer-events:none;overflow:hidden}.holiday-confetti span{position:absolute;font-size:22px;opacity:0;animation:confettiBurst 1s cubic-bezier(.16,.72,.24,1) forwards;filter:drop-shadow(0 0 8px rgba(255,216,107,.45))}
.ripple{position:absolute;z-index:1;border-radius:50%;pointer-events:none;width:12px;height:12px;background:rgba(255,255,255,.42);transform:translate(-50%,-50%) scale(0);animation:rippleOut .55s ease-out forwards}
@keyframes holidayAurora{0%{background-position:0% 35%}100%{background-position:100% 65%}}
@keyframes holidayBlobs{0%{transform:translate3d(-2%,1%,0) scale(.94) rotate(-2deg)}100%{transform:translate3d(3%,-2%,0) scale(1.06) rotate(3deg)}}
@keyframes holidayTitle{0%{background-position:0% 50%}100%{background-position:100% 50%}}
@keyframes holidayLogo{0%,100%{transform:rotate(-3deg)}50%{transform:rotate(3deg)}}
@keyframes holidayButton{0%,100%{background-position:0% 50%}50%{background-position:100% 50%}}
@keyframes holidaySweep{0%,68%{left:-45%;opacity:0}78%{opacity:1}100%{left:130%;opacity:0}}
@keyframes holidayBulb{0%{filter:brightness(.72) drop-shadow(0 0 3px currentColor);transform:scale(.9)}100%{filter:brightness(1.65) drop-shadow(0 0 10px currentColor);transform:scale(1.13)}}
@keyframes holidaySnow{0%{transform:translate3d(0,-8vh,0) rotate(0);opacity:0}8%{opacity:.8}50%{transform:translate3d(var(--drift),50vh,0) rotate(180deg);opacity:.75}100%{transform:translate3d(calc(var(--drift) * -0.65),110vh,0) rotate(360deg);opacity:0}}
@keyframes bokehDrift{0%{transform:translate3d(0,0,0) rotate(-8deg) scale(.9)}100%{transform:translate3d(9px,-14px,0) rotate(10deg) scale(1.13)}}
@keyframes baubleSwing{0%,100%{transform:rotate(-4deg)}50%{transform:rotate(4deg)}}
@keyframes rippleOut{to{transform:translate(-50%,-50%) scale(18);opacity:0}}
@keyframes holidayResult{from{opacity:0;transform:translateY(16px) scale(.97)}to{opacity:1;transform:translateY(0) scale(1)}}
@keyframes confettiBurst{0%{opacity:0;transform:translate(0,0) scale(.3) rotate(0)}15%{opacity:1}100%{opacity:0;transform:translate(var(--dx),var(--dy)) scale(1.15) rotate(250deg)}}
@media(hover:hover) and (pointer:fine){.card{transition:transform .35s cubic-bezier(.34,1.56,.64,1),border-color .25s,box-shadow .25s;transform:perspective(1100px) rotateX(var(--tilt-x,0deg)) rotateY(var(--tilt-y,0deg))}.card:hover{border-color:rgba(255,216,107,.35);box-shadow:inset 0 1px 0 rgba(255,255,255,.18),0 28px 76px rgba(0,0,0,.45),0 0 42px rgba(255,90,122,.1)}}
@media(max-width:560px){.card{backdrop-filter:blur(22px) saturate(160%);-webkit-backdrop-filter:blur(22px) saturate(160%)}.snowfall span:nth-child(n+17){display:none}.holiday-garland i{width:6px;height:9px}.holiday-tree{width:86px;right:-2%;bottom:1%;opacity:.24}.holiday-bokeh span:nth-child(n+5),.holiday-gift.gift-mid,.holiday-bauble.bauble-ice{display:none}.holiday-bauble{transform:scale(.8)}}
@media(prefers-reduced-motion:reduce){*,*:before,*:after{animation:none!important;transition:none!important;scroll-behavior:auto!important}.snowfall,.holiday-bokeh{display:none!important}.card{transform:none!important}}


/* Android / touch-device performance: fewer compositing layers */
@media(max-width:600px) and (pointer:coarse){
 body,body:after{animation:none!important}
 body:after{filter:blur(42px);opacity:.34}
 .card{backdrop-filter:blur(12px) saturate(135%);-webkit-backdrop-filter:blur(12px) saturate(135%);box-shadow:inset 0 1px 0 rgba(255,255,255,.11),0 14px 34px rgba(0,0,0,.34),0 0 20px rgba(255,90,122,.045)}
 .card:after{display:none}
 .btn,.api-state,.options,.api-box,.stat,.source,.result,.flow-steps,.profile-summary,.history-item{backdrop-filter:none!important;-webkit-backdrop-filter:none!important}
 .snowfall span:nth-child(n+11){display:none}
 .holiday-bokeh span:nth-child(n+5),.holiday-gift.gift-mid,.holiday-bauble.bauble-ice{display:none}
 .holiday-tree{width:76px;opacity:.19}
 .holiday-bauble{opacity:.8}
 .card{transform:none!important;transition:box-shadow .18s ease,border-color .18s ease}
 .btn,.primary,.history-item{transition:transform .16s ease,filter .16s ease,background .16s ease}
}


/* Extra Android rendering profile: prioritize stable scrolling and low GPU load */
@media(max-width:760px) and (pointer:coarse){
 html{scroll-behavior:auto!important}
 body{
  animation:none!important;background-color:#080611!important;background-image:
   radial-gradient(ellipse at 12% 0%,rgba(255,90,122,.10),transparent 36%),
   radial-gradient(ellipse at 88% 90%,rgba(95,227,161,.07),transparent 32%),
   #080611!important;background-size:auto!important;
 }
 body:after{display:none!important;animation:none!important}
 body:before{opacity:.018}
 .card{
  background:rgba(25,20,38,.97)!important;
  -webkit-backdrop-filter:none!important;backdrop-filter:none!important;
  box-shadow:0 8px 22px rgba(0,0,0,.30)!important;
  transform:none!important;transition:border-color .12s ease!important;
 }
 .card:before,.card:after,.card .card-head:before{display:none!important}
 .tags span,.status-pill,.top-link,.mini,.options,.api-box,.stat,.source,.api-state,
 .result,.flow-steps,.profile-summary,.compat-note,.history-item,.btn{
  -webkit-backdrop-filter:none!important;backdrop-filter:none!important;
 }
 .brand .logo,.hero h1,.primary{animation:none!important}
 .primary:after{display:none!important}
 .primary{background:linear-gradient(105deg,#ffd86b,#ff5a7a 62%,#5fe3a1)!important;box-shadow:0 5px 14px rgba(255,90,122,.15)!important}
 .snowfall span{filter:none!important;text-shadow:none!important;will-change:auto!important}
 .snowfall span:nth-child(n+7){display:none!important}
 .holiday-garland i{animation:none!important;filter:none!important;box-shadow:0 0 5px currentColor!important}
 .holiday-bokeh span{animation:none!important;filter:none!important;opacity:.10!important}
 .holiday-tree{filter:none!important;opacity:.13!important}
 .holiday-gift{animation:none!important;filter:none!important;opacity:.15!important}
 .holiday-bauble{animation:none!important;filter:none!important;box-shadow:none!important}
 .holiday-bauble:after{filter:none!important}
 .result.show,.connect-feedback.show{animation:none!important}
 .btn,.primary,.history-item{transition:transform .12s ease,background .12s ease!important}
 .btn:active,.primary:active,.history-item:active{transform:scale(.985)!important}
 .ripple{display:none!important}
 .side{content-visibility:visible}
}


/* Подсказки «Рекомендую» и блок защиты */
.rec{display:inline-block;margin:0 0 7px;padding:3px 9px;border-radius:99px;border:1px solid rgba(255,216,107,.4);background:rgba(255,216,107,.1);color:#ffe9a4;font-size:9px;font-weight:900;letter-spacing:.14em;text-transform:uppercase}
.safe-list{margin:0;padding:0;list-style:none;display:grid;gap:9px}
.safe-list li{position:relative;padding-left:16px;font-size:10px;line-height:1.5;color:var(--muted)}
.safe-list li:before{content:"✓";position:absolute;left:0;top:0;color:var(--green);font-weight:900}
@media(max-width:560px){.grid{grid-template-columns:1fr}}

</style>
</head>
<body>
<div class="snowfall" aria-hidden="true">
 <span>❄</span><span>✦</span><span>❅</span><span>❄</span><span>✧</span><span>❅</span>
 <span>❄</span><span>✦</span><span>❅</span><span>❄</span><span>✧</span><span>❅</span>
 <span>❄</span><span>✦</span><span>❅</span><span>❄</span>
</div>
<div class="holiday-garland" aria-hidden="true"><i></i><i></i><i></i><i></i><i></i><i></i><i></i><i></i><i></i><i></i><i></i></div>
<div class="shell">
<header class="top">
 <div class="brand"><div class="logo" aria-hidden="true"><svg viewBox="0 0 24 24" fill="none"><path d="M5 18 12 4l7 14h-4l-3-6-3 6H5Z" fill="currentColor"/><path d="M8 18h8" stroke="#fff" stroke-width="1.3" stroke-linecap="round"/></svg></div><div>NOVA WARP<small>CONFIG GENERATOR</small></div></div>
 <div class="top-right"><div class="status-pill" id="apiBadge"><i class="status-dot"></i><span id="apiBadgeText">API НАСТРОЕН</span></div></div>
</header>
<section class="hero">
 <div class="eyebrow">❄ NOVA WINTER EDITION · 2027 ❄</div>
 <h1>WARP.<br>БЕЗ ЛИШНИХ ШАГОВ.</h1>
 <p>Зимний выпуск NOVA: настрой DNS и параметры профиля. Приватный ключ создаётся на твоём устройстве.</p>
 <div class="tags"><span>Локальная генерация ключа</span><span>WARP Free</span><span>Экспорт .conf</span><span>Удобно на телефоне</span></div>
</section>
<main class="layout">
<section class="card">
 <div class="card-head"><div><h2>Параметры конфигурации</h2><p class="sub">Рекомендуемые значения уже выбраны. Меняй, только если знаешь зачем.</p></div><span class="mini">NOVA · 2.0</span></div>
 <div class="flow-steps" aria-label="Этапы генерации">
  <div class="flow-step active" id="flowStep1"><span>01</span><b>Устройство</b></div>
  <i class="flow-line"></i>
  <div class="flow-step active" id="flowStep2"><span>02</span><b>Параметры</b></div>
  <i class="flow-line"></i>
  <div class="flow-step" id="flowStep3"><span>03</span><b>Готовый файл</b></div>
 </div>
 <div class="profile-summary"><span class="profile-icon">◈</span><div><b>Cloudflare WARP · WireGuard</b><small>Стандартный профиль · без подмены протокола</small></div><span class="profile-tag">FREE</span></div>
 <div class="grid">
  <div class="field"><span class="rec">Рекомендую</span><label for="deviceType">Устройство</label><select id="deviceType"><option value="Android" selected>Android</option><option value="Windows">Windows</option><option value="Linux">Linux</option><option value="macOS">macOS</option><option value="iOS">iPhone / iPad</option></select><small>Выбери своё устройство. Передаётся при регистрации.</small></div>
  <div class="field"><span class="rec">Рекомендую</span><label for="mtu">MTU</label><select id="mtu"><option value="1280" selected>1280 · мобильный интернет</option><option value="1412">1412 · домашний PPPoE</option><option value="1420">1420 · Wi-Fi и кабель</option><option value="1320">1320 · запасной</option></select><small>Мобильный интернет — 1280. Wi-Fi дома — 1420. PPPoE — 1412. Если сайты зависают, ставь 1280.</small></div>
  <div class="field"><span class="rec">Рекомендую</span><label for="dnsPreset">DNS-пресеты</label><select id="dnsPreset">
   <option value="77.88.8.8, 77.88.8.1" selected>Яндекс DNS · для России</option>
   <option value="1.1.1.1, 1.0.0.1">Cloudflare · IPv4</option>
   <option value="1.1.1.1, 1.0.0.1, 2606:4700:4700::1111, 2606:4700:4700::1001">Cloudflare · IPv4 + IPv6</option>
   <option value="8.8.8.8, 8.8.4.4, 2001:4860:4860::8888, 2001:4860:4860::8844">Google Public DNS</option>
   <option value="9.9.9.10, 149.112.112.10, 2620:fe::10, 2620:fe::fe:10">Quad9</option>
   <option value="94.140.14.14, 94.140.15.15, 2a10:50c0::ad1:ff, 2a10:50c0::ad2:ff">AdGuard</option>
   <option value="193.233.112.67, 193.233.112.68, 5.175.161.3, 5.175.161.40, 192.255.159.240, 192.255.159.241">GeoHide</option>
   <option value="83.220.169.155, 212.109.195.93">Comss</option>
  </select><small>Иностранные DNS у части провайдеров не отвечают. Цена Яндекса: DNS-запросы уходят к нему.</small></div>
  <div class="field"><span class="rec">Рекомендую</span><label for="dns">Свои DNS-адреса</label><input id="dns" type="text" value="77.88.8.8, 77.88.8.1" spellcheck="false" autocomplete="off" placeholder="77.88.8.8, 77.88.8.1"><small>Оставь пресет. Свои адреса: до шести IPv4 или IPv6 через запятую. DoH-ссылки сюда не вставляются.</small></div>
  <div class="field"><span class="rec">Рекомендую</span><label for="keepalive">Keepalive</label><select id="keepalive"><option value="25" selected>25 секунд</option><option value="15">15 секунд</option><option value="30">30 секунд</option><option value="0">Выключен</option></select><small>Телефон на мобильном интернете: 25 секунд. Помогает не терять соединение за NAT, когда трафика нет. Дома на Wi-Fi можно выключить.</small></div>
  <div class="field"><span class="rec">Рекомендую</span><label for="endpointPort">Порт сервера</label><select id="endpointPort"><option value="2408" selected>2408 · стандартный WARP</option><option value="500">500</option><option value="4500">4500</option><option value="1701">1701</option><option value="854">854</option></select><small>Не подключается — попробуй 500 или 4500. Смена порта пересоберёт файл с тем же ключом.</small></div>
 </div>
 <div class="actions"><button class="btn purple" id="useRecommended" type="button">Вернуть рекомендуемые настройки</button></div>
 <div class="options"><div class="options-title">Маршрутизация</div><div class="field"><span class="rec">Рекомендую</span><label for="routes">Allowed IPs</label><select id="routes"><option value="0.0.0.0/0, ::/0" selected>Весь трафик · IPv4 + IPv6</option><option value="0.0.0.0/0">Только IPv4</option><option value="::/0">Только IPv6</option></select><small>Весь трафик — полный туннель. Если сайты по IPv6 зависают, выбери «Только IPv4»: тогда IPv6-трафик пойдёт мимо туннеля.</small></div></div>
 <div class="compat-note"><span class="compat-mark">!</span><div><b>Если не подключается</b><p>Смени порт, затем MTU на 1280. Если не работает ни один вариант, этот файл не рассчитан на обход блокировок WireGuard.</p></div></div>
 <label class="terms"><input type="checkbox" id="terms"><span>Я принимаю <a href="https://www.cloudflare.com/terms/" target="_blank" rel="noopener">условия использования Cloudflare</a> и разрешаю создать новую регистрацию WARP.</span></label>
 <button class="primary" id="generate"><span id="generateLabel">✦ СОЗДАТЬ WARP-КОНФИГ</span></button>
 <div class="tip"><strong>Важно:</strong> генератор создаёт регистрацию WARP Free, а не WARP+. Регистрация создаётся только по кнопке «Создать». Смена порта и других параметров пересобирает файл с тем же ключом. Не публикуй файл: в нём приватный ключ.</div>
 <div class="msg" id="message" role="status" aria-live="polite"></div>
 <section class="result" id="result">
  <div class="result-title">✓ Конфигурация готова</div><div class="meta" id="resultMeta">WireGuard · WARP Free</div>
  <textarea class="output" id="configOutput" readonly spellcheck="false" aria-label="Предварительный просмотр конфигурации"></textarea>
  <div class="actions"><button class="btn" id="toggleKeyVisibility">Показать приватный ключ</button><button class="btn purple" id="copy">Копировать полный конфиг</button><button class="btn" id="download">Скачать .conf</button></div>
  <div class="result-warning" id="keyPreviewNote">Приватный ключ скрыт в предпросмотре. Полный ключ будет добавлен в скачанный файл и при копировании.</div>
  <div class="connect-check"><b>Удалось подключиться?</b><div class="actions"><button class="btn" id="connectedYes">Да, работает</button><button class="btn" id="connectedNo">Нет, не работает</button></div><div class="connect-feedback" id="connectFeedback" aria-live="polite"></div></div>
 </section>
</section>
<aside class="side">
 <section class="card">
  <div class="card-head"><div><h2>Три шага</h2><p class="sub">Больше ничего устанавливать не нужно.</p></div></div>
  <div class="step"><span class="num">01</span><div><b>Выбери параметры</b><small>Устройство, DNS, MTU и маршруты.</small></div></div>
  <div class="step"><span class="num">02</span><div><b>Создай регистрацию</b><small>Приватный ключ остаётся в памяти браузера.</small></div></div>
  <div class="step"><span class="num">03</span><div><b>Скачай файл</b><small>Импортируй .conf в приложение WireGuard.</small></div></div>
  <div class="stats"><div class="stat"><b>32 байта</b><span>приватный ключ X25519</span></div><div class="stat"><b>0</b><span>приватных ключей на Worker</span></div></div>
 </section>
 <section class="card">
  <div class="card-head"><div><h2>Защита</h2><p class="sub">Что сайт делает и чего не делает</p></div></div>
  <ul class="safe-list">
   <li>Приватный ключ создаётся в браузере и не отправляется на сервер.</li>
   <li>Worker получает только публичный ключ, тип устройства и подтверждение условий. Ничего не сохраняет.</li>
   <li>История хранит параметры без ключей и конфигов.</li>
   <li>Ключ живёт в памяти вкладки. Закроешь страницу, ключ пропадёт: файл скачай заранее.</li>
  </ul>
 </section>
 <section class="card" hidden aria-hidden="true">
  <div class="card-head"><div><h2>Подключение API</h2><p class="sub">Адрес твоего Worker уже добавлен.</p></div><span class="mini">CLOUDFLARE</span></div>
  <div class="api-box"><h3>Worker URL</h3><p>Адрес используется для регистрации. Его можно изменить, если ты развернёшь другой Worker.</p>
   <div class="field"><label for="apiUrl">Адрес API</label><input id="apiUrl" type="url" inputmode="url" autocomplete="url" spellcheck="false" placeholder="https://имя.workers.dev"></div>
   <div class="api-actions"><button class="btn purple" id="saveApi">Сохранить</button><button class="btn" id="checkApi">Проверить API</button><button class="btn" id="resetApi">Вернуть мой адрес</button></div>
  </div>
  <div class="api-state" id="apiState"><i class="status-dot"></i><span>Адрес Worker сохранён в настройках сайта.</span></div>
  <p class="fine">На Worker отправляется только публичный ключ, выбранное устройство и подтверждение условий. Приватный ключ остаётся в браузере.</p>
 </section>
 <section class="card history-card">
  <div class="card-head"><div><h2>История генерации</h2><p class="sub">До 10 последних профилей · только в этом браузере</p></div><span class="mini" id="historyCount">0 / 10</span></div>
  <div id="historyList" class="history-list"><div class="history-empty">Пока нет созданных профилей.</div></div>
  <button class="btn history-clear" id="clearHistory" type="button">Очистить историю</button>
 </section>
 <section class="card" hidden aria-hidden="true">
  <div class="card-head"><div><h2>Полезные ссылки</h2><p class="sub">Документация и исходный код.</p></div></div>
  <div class="source"><div><b>Cloudflare WARP</b><small>Официальная документация</small></div><a href="https://developers.cloudflare.com/warp-client/" target="_blank" rel="noopener">Открыть ↗</a></div>
  <div class="source"><div><b>WireGuard</b><small>Установка и импорт конфигов</small></div><a href="https://www.wireguard.com/install/" target="_blank" rel="noopener">Открыть ↗</a></div>
 </section>
</aside>
</main>
<footer class="footer"><span>© NOVA WARP GENERATOR · Independent community project</span><span>🎄 С Новым годом! 🎄</span><span>Не связан с Cloudflare или WireGuard.</span></footer>
</div>
<script>
(function(){
"use strict";
const DEFAULT_API="https://nova-warp-generator-api.ivanbabov14.workers.dev";
const EXPECTED_API_VERSION="1.3.0";
const STORE="nova_warp_api_url_v2";
const HISTORY_KEY="nova_warp_history_v2";
const PORTS=[2408,500,1701,4500,854];
const DEFAULT_PORT=2408;
const RECOMMENDED={deviceType:"Android",mtu:"1280",dnsPreset:"77.88.8.8, 77.88.8.1",dns:"77.88.8.8, 77.88.8.1",keepalive:"25",endpointPort:"2408",routes:"0.0.0.0/0, ::/0"};
const $=id=>document.getElementById(id);
let configText="",fileName="NOVA-WARP.conf",busy=false,privateKeyVisible=false;
// Последняя регистрация хранится только в памяти страницы.
// По ней файл пересобирается без новой регистрации, когда меняется порт или параметры.
let lastKey=null,lastRegistration=null,lastCreatedText="";

function showMessage(message,type){const el=$("message");el.textContent=message;el.className="msg show "+type;}
function setFlow(step){
 ["flowStep1","flowStep2","flowStep3"].forEach((id,index)=>{
  const node=$(id);
  if(!node)return;
  node.classList.toggle("active",index<step);
  node.classList.toggle("done",index+1<step);
 });
}
function currentPort(){return Number($("endpointPort").value)||DEFAULT_PORT;}
function readHistory(){
 try{const raw=JSON.parse(localStorage.getItem(HISTORY_KEY)||"[]");return Array.isArray(raw)?raw.slice(0,10):[];}catch(_){return [];}
}
function renderHistory(){
 const entries=readHistory(),list=$("historyList");
 $("historyCount").textContent=entries.length+" / 10";
 if(!entries.length){list.innerHTML='<div class="history-empty">Пока нет созданных профилей.</div>';return;}
 list.innerHTML="";
 entries.forEach(entry=>{
  const button=document.createElement("button");
  button.type="button";button.className="history-item";
  const icon=document.createElement("span");icon.className="history-icon";icon.textContent="◈";
  const details=document.createElement("span");
  const title=document.createElement("b");title.textContent=(entry.device||"Устройство")+" · "+(entry.dnsName||"DNS");
  const sub=document.createElement("small");
  sub.textContent=new Date(entry.created).toLocaleString("ru-RU")+" · MTU "+entry.mtu+" · порт "+(entry.port||DEFAULT_PORT);
  details.append(title,sub);button.append(icon,details);
  button.addEventListener("click",()=>{
   $("deviceType").value=entry.device||"Android";
   $("mtu").value=String(entry.mtu||1280);
   $("dns").value=entry.dns||"77.88.8.8, 77.88.8.1";
   const match=Array.from($("dnsPreset").options).find(o=>o.value===$("dns").value);
   if(match)$("dnsPreset").value=match.value;
   $("keepalive").value=String(entry.keepalive??25);
   $("routes").value=entry.routes||"0.0.0.0/0, ::/0";
   $("endpointPort").value=String(PORTS.includes(entry.port)?entry.port:DEFAULT_PORT);
   showMessage("Параметры истории загружены. Создай новую регистрацию, чтобы получить новый ключ.","info");
   $("generate").scrollIntoView({behavior:"smooth",block:"center"});
  });
  list.appendChild(button);
 });
}
function saveHistory(){
 const dnsValue=$("dns").value;
 const match=Array.from($("dnsPreset").options).find(o=>o.value===dnsValue);
 const entry={
  created:new Date().toISOString(),
  device:$("deviceType").value,
  mtu:Number($("mtu").value),
  dns:dnsValue,
  dnsName:match?match.textContent.trim():"Свой DNS",
  keepalive:Number($("keepalive").value),
  routes:$("routes").value,
  port:currentPort()
 };
 const entries=[entry,...readHistory()].slice(0,10);
 try{localStorage.setItem(HISTORY_KEY,JSON.stringify(entries));}catch(_){}
 renderHistory();
}
function renderConfigPreview(){
 const match=configText.match(/^PrivateKey\s*=\s*(.+)$/m);
 if(!match){$("configOutput").value=configText;return;}
 const masked=privateKeyVisible?match[0]:"PrivateKey = ••••••••••••••••••••••••••••••••";
 $("configOutput").value=configText.replace(match[0],masked);
 $("toggleKeyVisibility").textContent=privateKeyVisible?"Скрыть приватный ключ":"Показать приватный ключ";
 $("keyPreviewNote").textContent=privateKeyVisible
  ?"Приватный ключ виден на экране. Не делай скриншоты и не показывай конфиг другим."
  :"Приватный ключ скрыт в предпросмотре. Полный ключ добавляется в файл и при копировании.";
}

function normalizeApi(value){
 const raw=String(value||"").trim();
 if(!raw)throw new Error("Вставь адрес Worker.");
 let u;try{u=new URL(raw);}catch(_){throw new Error("Проверь адрес Worker. Нужна полная ссылка https://...workers.dev");}
 if(u.protocol!=="https:")throw new Error("Worker должен использовать HTTPS.");
 if(u.username||u.password||u.search||u.hash)throw new Error("Укажи только адрес Worker, без логина, параметров и якоря.");
 if(u.pathname!=="/"&&u.pathname!=="")throw new Error("Удали путь после домена. Нужен только основной адрес Worker.");
 return u.origin;
}
function storedApi(){try{return localStorage.getItem(STORE)||"";}catch(_){return "";}}
function getApi(){try{return normalizeApi(storedApi()||DEFAULT_API);}catch(_){return DEFAULT_API;}}
function setBadge(text,ready){
 $("apiBadgeText").textContent=text;
 $("apiBadge").classList.toggle("ready",!!ready);
}
function updateApiState(text,ready){
 $("apiState").querySelector("span").textContent=text;
 $("apiState").querySelector(".status-dot").style.background=ready?"var(--green)":"var(--amber)";
 setBadge(ready?"АДРЕС СОХРАНЁН":"ПРОВЕРЬ АДРЕС",ready);
}
function bytesToBase64(bytes){
 let binary="";for(let i=0;i<bytes.length;i++)binary+=String.fromCharCode(bytes[i]);return btoa(binary);
}
function base64UrlToBytes(value){
 const normalized=value.replace(/-/g,"+").replace(/_/g,"/");
 const padded=normalized+"=".repeat((4-normalized.length%4)%4);
 const binary=atob(padded);
 return Uint8Array.from(binary,ch=>ch.charCodeAt(0));
}
async function createKeyPair(){
 if(!window.crypto||!crypto.subtle)throw new Error("В браузере недоступна безопасная генерация ключей. Открой сайт через HTTPS в актуальном браузере.");
 let pair;
 try{pair=await crypto.subtle.generateKey({name:"X25519"},true,["deriveBits"]);}
 catch(_){throw new Error("Этот браузер не поддерживает X25519 через Web Crypto. Обнови браузер и попробуй снова.");}
 const publicJwk=await crypto.subtle.exportKey("jwk",pair.publicKey);
 const privateJwk=await crypto.subtle.exportKey("jwk",pair.privateKey);
 if(!publicJwk.x||!privateJwk.d)throw new Error("Браузер не смог экспортировать X25519-ключи.");
 const publicBytes=base64UrlToBytes(publicJwk.x);
 const privateBytes=base64UrlToBytes(privateJwk.d);
 if(publicBytes.length!==32||privateBytes.length!==32)throw new Error("Неверная длина X25519-ключа.");
 // Store the private scalar in the clamped WireGuard representation.
 privateBytes[0]&=248;
 privateBytes[31]&=127;
 privateBytes[31]|=64;
 const rawPublic=new Uint8Array(await crypto.subtle.exportKey("raw",pair.publicKey));
 if(rawPublic.length!==32||rawPublic.some((byte,index)=>byte!==publicBytes[index]))throw new Error("Пара ключей X25519 не прошла внутреннюю проверку.");
 return {publicKey:bytesToBase64(publicBytes),privateKey:bytesToBase64(privateBytes)};
}
async function registerDevice(publicKey,deviceType,endpointPort){
 const url=getApi()+"/api/register";
 const controller=new AbortController();
 const timeout=setTimeout(()=>controller.abort(),28000);
 let response;
 try{
  response=await fetch(url,{
   method:"POST",mode:"cors",credentials:"omit",cache:"no-store",
   headers:{"Content-Type":"application/json"},
   body:JSON.stringify({publicKey:publicKey,deviceType:deviceType,tosAccepted:$("terms").checked,endpointPort:endpointPort}),
   signal:controller.signal
  });
 }catch(error){
  if(error&&error.name==="AbortError")throw new Error("Worker не ответил за 28 секунд. Попробуй ещё раз.");
  throw new Error("Не удалось связаться с Worker. Проверь адрес API и то, что Worker опубликован.");
 }finally{clearTimeout(timeout);}
 let data;
 try{data=await response.json();}catch(_){throw new Error("Worker вернул неправильный ответ. Проверь, что в Cloudflare опубликован код NOVA.");}
 if(response.status===429)throw new Error("Слишком много запросов. Подожди немного и попробуй снова.");
 if(!response.ok||!data||data.ok!==true)throw new Error(data&&data.error?String(data.error):"Ошибка API: HTTP "+response.status);
 return data;
}
function validBase64Key(value){
 if(typeof value!=="string"||!/^[A-Za-z0-9+/]{43}=$/.test(value))return false;
 try{return atob(value).length===32;}catch(_){return false;}
}
function validIPv4(value){
 const parts=value.split(".");
 return parts.length===4&&parts.every(part=>/^\d{1,3}$/.test(part)&&Number(part)>=0&&Number(part)<=255);
}
function validIPv6(value){
 if(!value.includes(":")||/[^0-9a-fA-F:]/.test(value))return false;
 if((value.match(/::/g)||[]).length>1)return false;
 const compressed=value.includes("::");
 const groups=value.split(":").filter(Boolean);
 if(groups.some(group=>group.length>4))return false;
 return compressed?groups.length<8:groups.length===8;
}
function validHost(host){
 if(typeof host!=="string"||!host)return false;
 if(host.includes(":"))return /^[0-9A-Fa-f:]+$/.test(host);
 return /^[A-Za-z0-9.-]{1,253}$/.test(host);
}
function normalizeAddress(value,prefix,label){
 const raw=String(value||"").trim();
 if(!raw)throw new Error("Cloudflare не вернул адрес "+label+".");
 const parts=raw.split("/");
 const ip=parts[0];
 if(parts.length>2)throw new Error("Cloudflare вернул некорректный адрес "+label+".");
 if(prefix===32){
  if(!validIPv4(ip))throw new Error("Cloudflare вернул некорректный IPv4-адрес.");
 }else if(!validIPv6(ip))throw new Error("Cloudflare вернул некорректный IPv6-адрес.");
 if(parts.length===2&&!/^\d{1,3}$/.test(parts[1]))throw new Error("Cloudflare вернул некорректную маску адреса.");
 return raw.includes("/")?raw:raw+"/"+prefix;
}
// Worker 1.3.0 отдаёт {host, port}. Старый Worker отдаёт строку "host:port" или "[ipv6]:port".
// Порт в любом случае берётся тот, который выбрал пользователь.
function endpointParts(endpoint){
 if(typeof endpoint==="string"){
  const match=endpoint.match(/^\[([0-9A-Fa-f:]+)\]:(\d{1,5})$|^([A-Za-z0-9.-]+):(\d{1,5})$/);
  if(!match)throw new Error("Cloudflare вернул некорректный адрес сервера. Обнови Worker до версии 1.3.0.");
  return {host:match[1]||match[3]};
 }
 if(endpoint&&typeof endpoint==="object")return {host:String(endpoint.host||"")};
 throw new Error("Cloudflare вернул некорректный адрес сервера. Обнови Worker до версии 1.3.0.");
}
function formatEndpoint(host,port){
 if(!validHost(host))throw new Error("Cloudflare вернул некорректный адрес сервера. Обнови Worker до версии 1.3.0.");
 if(!PORTS.includes(port))throw new Error("Порт сервера не поддерживается.");
 return host.includes(":")?"["+host+"]:"+port:host+":"+port;
}
function normalizeDns(value){
 const servers=String(value||"").split(",").map(item=>item.trim()).filter(Boolean);
 if(!servers.length)throw new Error("Укажи хотя бы один DNS-сервер.");
 if(servers.length>6)throw new Error("Можно указать не более шести DNS-серверов.");
 for(const server of servers){
  if(!validIPv4(server)&&!validIPv6(server))throw new Error("Некорректный DNS: "+server+". Вводи IPv4 или IPv6 адреса, разделённые запятыми.");
 }
 return servers.join(", ");
}
function buildConfig(key,registration,port){
 const addresses=registration.addresses||{},peer=registration.peer||{};
 if(!validBase64Key(peer.publicKey))throw new Error("Cloudflare вернул некорректный публичный ключ сервера.");
 const endpoint=formatEndpoint(endpointParts(registration.endpoint).host,port);
 const addressList=[normalizeAddress(addresses.v4,32,"IPv4")];
 if(addresses.v6)addressList.push(normalizeAddress(addresses.v6,128,"IPv6"));
 const lines=[
  "[Interface]",
  "PrivateKey = "+key.privateKey,
  "Address = "+addressList.join(", "),
  "DNS = "+normalizeDns($("dns").value),
  "MTU = "+$("mtu").value,
  "",
  "[Peer]",
  "PublicKey = "+peer.publicKey,
  "AllowedIPs = "+$("routes").value,
  "Endpoint = "+endpoint
 ];
 const keepalive=Number($("keepalive").value);
 if(keepalive>0)lines.push("PersistentKeepalive = "+keepalive);
 return lines.join("\n")+"\n";
}
// Пересобирает файл из сохранённой регистрации: ключ и адреса те же, меняются только параметры.
function rebuildFromLast(){
 if(!lastKey||!lastRegistration)return false;
 try{
  const port=currentPort();
  configText=buildConfig(lastKey,lastRegistration,port);
  renderConfigPreview();
  $("resultMeta").textContent="WireGuard · WARP Free · порт "+port+" · "+lastCreatedText;
  return true;
 }catch(error){
  showMessage(error&&error.message?error.message:"Не удалось пересобрать конфиг.","error");
  return false;
 }
}
function afterSettingsChanged(){
 if(!lastKey||!lastRegistration){setFlow(2);return;}
 if(rebuildFromLast()){
  setFlow(3);
  showMessage("Файл пересобран с новыми параметрами. Регистрация и ключ прежние. Скачай или скопируй файл заново.","info");
 }
}
function applyRecommended(){
 $("deviceType").value=RECOMMENDED.deviceType;
 $("mtu").value=RECOMMENDED.mtu;
 $("dnsPreset").value=RECOMMENDED.dnsPreset;
 $("dns").value=RECOMMENDED.dns;
 $("keepalive").value=RECOMMENDED.keepalive;
 $("endpointPort").value=RECOMMENDED.endpointPort;
 $("routes").value=RECOMMENDED.routes;
 if(lastKey&&lastRegistration){
  if(rebuildFromLast()){
   setFlow(3);
   showMessage("Рекомендуемые настройки применены. Файл пересобран, ключ прежний.","ok");
  }
  return;
 }
 setFlow(2);
 showMessage("Рекомендуемые настройки применены. Теперь создай конфиг.","ok");
}
async function generate(){
 if(busy)return;
 if(!$("terms").checked){showMessage("Поставь галочку, чтобы подтвердить условия Cloudflare.","error");$("terms").focus();return;}
 try{normalizeApi(getApi());normalizeDns($("dns").value);}catch(error){showMessage(error.message,"error");return;}
 busy=true;
 $("generate").disabled=true;
 $("generateLabel").innerHTML='<span class="spinner"></span>СОЗДАЁМ РЕГИСТРАЦИЮ…';
 $("result").classList.remove("show");
 showMessage("Создаём ключ на устройстве и регистрируем его в Cloudflare…","info");
 try{
  const key=await createKeyPair();
  const port=currentPort();
  const registration=await registerDevice(key.publicKey,$("deviceType").value,port);
  const built=buildConfig(key,registration,port);
  const now=new Date();
  lastKey=key;
  lastRegistration=registration;
  lastCreatedText=now.toLocaleString("ru-RU");
  configText=built;
  fileName="NOVA-WARP-"+now.toISOString().replace(/[-:]/g,"").replace(/\.\d{3}Z$/,"Z")+".conf";
  privateKeyVisible=false;
  renderConfigPreview();
  $("resultMeta").textContent="WireGuard · WARP Free · порт "+port+" · "+lastCreatedText;
  $("result").classList.add("show");
  launchHolidayConfetti();
  setFlow(3);
  saveHistory();
  showMessage("Готово. Регистрация создана. Если не подключается, смени порт: файл пересоберётся с тем же ключом.","ok");
  $("result").scrollIntoView({behavior:window.matchMedia("(max-width:760px) and (pointer:coarse)").matches?"auto":"smooth",block:"nearest"});
 }catch(error){
  setFlow(2);
  showMessage(error&&error.message?error.message:"Неизвестная ошибка генерации.","error");
 }finally{
  busy=false;
  $("generate").disabled=false;
  $("generateLabel").textContent="✦ СОЗДАТЬ WARP-КОНФИГ";
 }
}
function saveApi(){
 try{
  const value=normalizeApi($("apiUrl").value);
  localStorage.setItem(STORE,value);
  $("apiUrl").value=value;
  updateApiState("Адрес сохранён в этом браузере: "+value,true);
  showMessage("Адрес Worker сохранён. Можно создавать конфигурацию.","ok");
 }catch(error){showMessage(error.message||"Не удалось сохранить адрес.","error");}
}
async function checkApi(){
 const button=$("checkApi");
 button.disabled=true;
 const oldLabel=button.textContent;
 button.textContent="Проверяем…";
 const controller=new AbortController();
 const timeout=setTimeout(()=>controller.abort(),10000);
 try{
  const response=await fetch(getApi()+"/health",{method:"GET",mode:"cors",credentials:"omit",cache:"no-store",headers:{"Accept":"application/json"},signal:controller.signal});
  let data=null;
  try{data=await response.json();}catch(_){}
  if(response.status===404||(data&&data.error==="Маршрут не найден.")){
   throw new Error("В Worker ещё старая версия. Открой Cloudflare → Worker → Edit code, вставь актуальный файл worker/index.js из GitHub и нажми Deploy.");
  }
  if(!response.ok||!data||data.ok!==true){
   throw new Error(data&&data.error?data.error:"Worker вернул неожиданный ответ.");
  }
  if(data.version!==EXPECTED_API_VERSION){
   throw new Error("Worker отвечает, но это версия "+(data.version||"?")+". Нужна "+EXPECTED_API_VERSION+": вставь актуальный worker/index.js в Cloudflare и нажми Deploy.");
  }
  updateApiState("Worker отвечает · версия "+data.version,true);
  showMessage("Связь с NOVA API работает. Можно генерировать конфиг.","ok");
 }catch(error){
  const message=error&&error.name==="AbortError"?"Worker не ответил за 10 секунд.":(error&&error.message?error.message:"Не удалось проверить API. Проверь Worker URL и CORS.");
  updateApiState("Проверка API не пройдена.",false);
  showMessage(message,"error");
 }finally{
  clearTimeout(timeout);
  button.disabled=false;
  button.textContent=oldLabel;
 }
}
function resetApi(){
 try{localStorage.removeItem(STORE);}catch(_){}
 $("apiUrl").value=DEFAULT_API;
 updateApiState("Используется твой основной NOVA Worker.",true);
 showMessage("Основной адрес NOVA Worker восстановлен.","info");
}
async function copyConfig(){
 if(!configText)return;
 try{
  await navigator.clipboard.writeText(configText);
  showMessage("Конфигурация скопирована. Береги приватный ключ.","ok");
 }catch(_){
  $("configOutput").focus();$("configOutput").select();
  showMessage("Автокопирование недоступно. Текст выделен — скопируй его вручную.","info");
 }
}
function downloadConfig(){
 if(!configText)return;
 const blob=new Blob([configText],{type:"text/plain;charset=utf-8"});
 const url=URL.createObjectURL(blob);
 const link=document.createElement("a");
 link.href=url;link.download=fileName;
 document.body.appendChild(link);link.click();link.remove();
 setTimeout(()=>URL.revokeObjectURL(url),1200);
}
$("generate").addEventListener("click",generate);
$("deviceType").addEventListener("change",()=>{if(!lastKey)setFlow(1);});
$("dnsPreset").addEventListener("change",()=>{$("dns").value=$("dnsPreset").value;afterSettingsChanged();});
$("dns").addEventListener("input",()=>setFlow(2));
$("dns").addEventListener("change",afterSettingsChanged);
$("mtu").addEventListener("change",afterSettingsChanged);
$("keepalive").addEventListener("change",afterSettingsChanged);
$("routes").addEventListener("change",afterSettingsChanged);
$("endpointPort").addEventListener("change",afterSettingsChanged);
$("useRecommended").addEventListener("click",applyRecommended);
$("toggleKeyVisibility").addEventListener("click",()=>{privateKeyVisible=!privateKeyVisible;renderConfigPreview();});
$("connectedYes").addEventListener("click",()=>{$("connectFeedback").textContent="Отлично. Сохрани файл в надёжном месте и не передавай приватный ключ другим людям.";$("connectFeedback").classList.add("show");});
$("connectedNo").addEventListener("click",()=>{$("connectFeedback").textContent="Смени порт (500 или 4500) или MTU на 1280. Файл пересоберётся с тем же ключом. Проверь дату и время на телефоне. Если клиент пишет об ошибке импорта, пришли только текст ошибки, без конфига и ключа.";$("connectFeedback").classList.add("show");});
$("clearHistory").addEventListener("click",()=>{try{localStorage.removeItem(HISTORY_KEY);}catch(_){}renderHistory();showMessage("История очищена. Ключи и файлы история не хранит.","info");});
$("saveApi").addEventListener("click",saveApi);
$("resetApi").addEventListener("click",resetApi);
$("checkApi").addEventListener("click",checkApi);
$("copy").addEventListener("click",copyConfig);
$("download").addEventListener("click",downloadConfig);

function createHolidayAtmosphere(){
 const mobileDevice=window.matchMedia("(max-width:760px) and (pointer:coarse)").matches;
 const snow=document.querySelector(".snowfall");
 if(snow){
  snow.textContent="";
  const flakes=["❄","✦","❅","✧"];
  const snowCount=mobileDevice?6:28;
  for(let i=0;i<snowCount;i++){
   const flake=document.createElement("span");
   flake.className=i<10?"depth-near":i<19?"depth-mid":"depth-far";
   flake.textContent=flakes[i%flakes.length];
   flake.style.setProperty("--x",(Math.random()*100).toFixed(2)+"%");
   flake.style.setProperty("--size",(8+Math.random()*15).toFixed(1)+"px");
   flake.style.setProperty("--duration",(17+Math.random()*31).toFixed(1)+"s");
   flake.style.setProperty("--delay",(-Math.random()*42).toFixed(1)+"s");
   flake.style.setProperty("--drift",(-42+Math.random()*84).toFixed(1)+"px");
   snow.appendChild(flake);
  }
 }
 const garland=document.querySelector(".holiday-garland");
 if(garland){
  const lampCount=mobileDevice?8:14;
  while(garland.querySelectorAll("i").length<lampCount)garland.appendChild(document.createElement("i"));
  while(garland.querySelectorAll("i").length>lampCount)garland.lastElementChild.remove();
 }
 if(!document.querySelector(".holiday-atmosphere")){
  const decor=document.createElement("div");
  decor.className="holiday-atmosphere";
  decor.setAttribute("aria-hidden","true");
  decor.innerHTML='<div class="holiday-bokeh"><span>🎄</span><span>🔔</span><span>🎁</span><span>⭐</span><span>❄️</span><span>✨</span></div><svg class="holiday-tree" viewBox="0 0 160 220" fill="none" xmlns="http://www.w3.org/2000/svg"><defs><radialGradient id="treeBallGold" cx="28%" cy="22%" r="80%"><stop stop-color="#fff8cf"/><stop offset=".22" stop-color="#ffd86b"/><stop offset="1" stop-color="#9b582d"/></radialGradient><radialGradient id="treeBallRed" cx="28%" cy="22%" r="80%"><stop stop-color="#fff"/><stop offset=".2" stop-color="#ff9cae"/><stop offset="1" stop-color="#a91f54"/></radialGradient><radialGradient id="treeBallIce" cx="28%" cy="22%" r="80%"><stop stop-color="#fff"/><stop offset=".25" stop-color="#cde8ff"/><stop offset="1" stop-color="#537baf"/></radialGradient></defs><path d="M80 18 45 76h20L32 126h31L20 177h120l-43-51h31L95 76h20L80 18Z" fill="#1f9b69" stroke="#80f0ba" stroke-opacity=".55" stroke-width="2"/><rect x="70" y="174" width="20" height="31" rx="3" fill="#8b542f"/><path d="m80 2 4.8 10 11 1.6-8 7.7 1.9 10.9L80 27l-9.7 5.2 1.9-10.9-8-7.7 11-1.6L80 2Z" fill="#ffd86b" stroke="#fff0b4" stroke-width="1.5"/><circle cx="57" cy="86" r="5" fill="url(#treeBallRed)"/><circle cx="97" cy="98" r="5" fill="url(#treeBallGold)"/><circle cx="75" cy="119" r="5.5" fill="url(#treeBallIce)"/><circle cx="112" cy="145" r="5.5" fill="url(#treeBallRed)"/><circle cx="47" cy="151" r="5" fill="url(#treeBallGold)"/><circle cx="83" cy="160" r="5" fill="url(#treeBallIce)"/><path d="M47 80q33 18 67 0M34 129q46 24 92 0" stroke="#ffd86b" stroke-opacity=".75" stroke-width="2" stroke-linecap="round" fill="none"/></svg><span class="holiday-gift gift-left">🎁</span><span class="holiday-gift gift-right">🎁</span><span class="holiday-gift gift-mid">🎁</span>';
  document.body.appendChild(decor);
 }
 if(!document.querySelector(".holiday-bauble.bauble-red")){
  const ornaments=document.createElement("div");
  ornaments.setAttribute("aria-hidden","true");
  ornaments.innerHTML='<i class="holiday-bauble bauble-red"></i><i class="holiday-bauble bauble-gold"></i><i class="holiday-bauble bauble-ice"></i>';
  document.body.appendChild(ornaments);
 }
}
function initHolidayInteractions(){
 document.addEventListener("pointerdown",event=>{
  const button=event.target.closest("button");
  if(!button||button.disabled||window.matchMedia("(prefers-reduced-motion: reduce)").matches)return;
  const rect=button.getBoundingClientRect();
  const ripple=document.createElement("span");
  ripple.className="ripple";
  ripple.style.left=(event.clientX-rect.left)+"px";
  ripple.style.top=(event.clientY-rect.top)+"px";
  button.appendChild(ripple);
  ripple.addEventListener("animationend",()=>ripple.remove(),{once:true});
 });
 if(window.matchMedia("(hover: hover) and (pointer: fine)").matches){
  document.querySelectorAll(".card").forEach(card=>{
   card.addEventListener("pointermove",event=>{
    const rect=card.getBoundingClientRect();
    const px=(event.clientX-rect.left)/rect.width;
    const py=(event.clientY-rect.top)/rect.height;
    card.style.setProperty("--tilt-y",((px-.5)*5.5).toFixed(2)+"deg");
    card.style.setProperty("--tilt-x",((.5-py)*4.5).toFixed(2)+"deg");
   });
   card.addEventListener("pointerleave",()=>{
    card.style.setProperty("--tilt-x","0deg");card.style.setProperty("--tilt-y","0deg");
   });
  });
 }
}
function launchHolidayConfetti(){
 const mobileDevice=window.matchMedia("(max-width:760px) and (pointer:coarse)").matches;
 if(window.matchMedia("(prefers-reduced-motion: reduce)").matches)return;
 const result=$("result"),rect=result.getBoundingClientRect();
 const centerX=Math.min(window.innerWidth-20,Math.max(20,rect.left+rect.width/2));
 const centerY=Math.min(window.innerHeight-20,Math.max(20,rect.top+Math.min(rect.height*.24,75)));
 const layer=document.createElement("div");
 layer.className="holiday-confetti";layer.setAttribute("aria-hidden","true");
 const icons=["🎉","⭐","🎊","❄️","✨","🎁","✦"];
 const confettiCount=mobileDevice?8:14;
 for(let i=0;i<confettiCount;i++){
  const bit=document.createElement("span"),angle=(Math.PI*2*i)/confettiCount,distance=mobileDevice?58+(i%3)*18:72+(i%4)*29;
  bit.textContent=icons[i%icons.length];bit.style.left=centerX+"px";bit.style.top=centerY+"px";
  bit.style.setProperty("--dx",(Math.cos(angle)*distance)+"px");
  bit.style.setProperty("--dy",(Math.sin(angle)*distance)+"px");
  bit.style.animationDelay=(i*.012)+"s";layer.appendChild(bit);
 }
 document.body.appendChild(layer);window.setTimeout(()=>layer.remove(),1250);
}

createHolidayAtmosphere();
initHolidayInteractions();
const initialApi=getApi();
$("apiUrl").value=initialApi;
updateApiState("Используется NOVA Worker: "+initialApi,true);
renderHistory();
setFlow(1);
})();
</script>
</body>
</html>
