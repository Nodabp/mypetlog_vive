import {createRequire} from 'node:module';
import {pathToFileURL} from 'node:url';
import path from 'node:path';
const root=path.resolve(process.argv[2]), destination=path.resolve(process.argv[3]);
const require=createRequire(path.join(root,'package.json'));
const {build}=await import(pathToFileURL(require.resolve('vite')).href);
await build({root,envDir:false,mode:'local-runtime',build:{outDir:destination,emptyOutDir:false},define:{
  'import.meta.env.VITE_API_SERVER_HOST':JSON.stringify('http://localhost:8081'),
  'import.meta.env.VITE_LOCAL_SERVICES':JSON.stringify('true'),
  'import.meta.env.VITE_TOSS_CLIENTKEY':JSON.stringify(''),
  'import.meta.env.VITE_TOSS_CUSTOMERKEY':JSON.stringify(''),
}});
