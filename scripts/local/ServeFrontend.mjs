// Dependency-free local runtime server. No Vite, node_modules, or source watching.
import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
const root=fs.realpathSync(process.argv[2]);
const types={'.html':'text/html; charset=utf-8','.js':'text/javascript','.css':'text/css','.json':'application/json','.svg':'image/svg+xml','.png':'image/png','.jpg':'image/jpeg','.jpeg':'image/jpeg','.webp':'image/webp','.gif':'image/gif','.woff2':'font/woff2','.woff':'font/woff','.ico':'image/x-icon'};
const server=http.createServer(async(req,res)=>{
  try {
    if(!['GET','HEAD'].includes(req.method)){res.writeHead(405).end();return;}
    const requested=decodeURIComponent(new URL(req.url,'http://localhost').pathname);
    if(requested.includes('\0') || requested.includes('\\')){res.writeHead(400).end();return;}
    let file=path.resolve(root,'.'+requested);
    if(file!==root && !file.startsWith(root+path.sep)){res.writeHead(404).end();return;}
    if(!fs.existsSync(file) || !fs.statSync(file).isFile()) {
      if(path.extname(requested)){res.writeHead(404).end();return;}
      file=path.join(root,'index.html');
    }
    file=fs.realpathSync(file);
    if(!file.startsWith(root+path.sep)){res.writeHead(404).end();return;}
    const bytes=await fs.promises.readFile(file);
    res.writeHead(200,{'Content-Type':types[path.extname(file)]??'application/octet-stream','Content-Length':bytes.length,'Cache-Control':'no-cache','X-Content-Type-Options':'nosniff'});
    res.end(req.method==='HEAD'?undefined:bytes);
  } catch {if(!res.headersSent)res.writeHead(404);res.end();}
}).listen(Number(process.argv[3]??5173),'127.0.0.1',()=>console.log('Local frontend runtime ready on 127.0.0.1:'+server.address().port));
