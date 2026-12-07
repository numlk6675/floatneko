import { once } from 'node:events';
import { AcpAgentBridge } from './acpBridge.js';
import { createApp } from './app.js';
import { loadConfig } from './config.js';
import { PersonaRegistry } from './personaExtension.js';
import { StickerCatalog } from './stickers.js';
import { ChatStore } from './store.js';
import { UploadStore } from './uploads.js';

async function main(): Promise<void> {
  const config = loadConfig();
  const personas = new PersonaRegistry(config);
  const effective = personas.getEffective();
  const stickers = new StickerCatalog(effective.stickersDir);
  const uploads = new UploadStore(config.dataDir);
  const store = new ChatStore({ ...config, botName: effective.botName });
  const bridge = new AcpAgentBridge(config);
  try {
    const { server, close } = createApp({ config, store, stickers, uploads, bridge, personas });
    try {
      server.listen(config.port, config.host);
      await once(server, 'listening');
    } catch (error) {
      await close();
      throw error;
    }
    const address = server.address();
    if (address && typeof address === 'object') config.port = address.port;
    console.log(`${effective.botName} (FloatNeko Gateway)`);
    console.log(`Data Dir:      ${config.dataDir}`);
    console.log(`Persona File:  ${personas.getPersonaFilePath()}`);
    console.log(`Local Panel:   http://127.0.0.1:${config.port}/desktop`);
    console.log('Tailscale URL: ' + (config.tailscaleIp
      ? `http://${config.tailscaleIp}:${config.port} (token: ****${config.token.length > 4 ? config.token.slice(-4) : ''}, view full QR in local panel)`
      : 'Tailscale IPv4 unavailable'));
    void bridge.warmup(effective.cwd).catch((error) => {
      console.warn('Background agy warmup skipped:', error instanceof Error ? error.message : String(error));
    });

    let stopping = false;
    const shutdown = async () => {
      if (stopping) return;
      stopping = true;
      try {
        await close();
      } finally {
        store.close();
      }
    };
    for (const signal of ['SIGINT', 'SIGTERM'] as const) {
      process.on(signal, () => {
        void shutdown().catch((error) => {
          console.error('Gateway shutdown failed', error);
          process.exitCode = 1;
        });
      });
    }
  } catch (error) {
    store.close();
    throw error;
  }
}

main().catch((error) => {
  console.error('Gateway startup failed', error);
  process.exitCode = 1;
});
