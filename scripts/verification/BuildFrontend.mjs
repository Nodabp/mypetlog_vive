import {createRequire} from 'node:module';
import {pathToFileURL, fileURLToPath} from 'node:url';
import path from 'node:path';

const root = fileURLToPath(new URL('../../mypetlog_customer-main/', import.meta.url));
const require = createRequire(path.join(root, 'package.json'));
const {build} = await import(pathToFileURL(require.resolve('vite')).href);
await build({root, envDir: false, mode: 'verification', define: {
    'import.meta.env.VITE_API_SERVER_HOST': JSON.stringify('http://127.0.0.1:8081'),
    'import.meta.env.VITE_TOSS_CLIENTKEY': JSON.stringify(''),
    'import.meta.env.VITE_TOSS_CUSTOMERKEY': JSON.stringify(''),
}});
