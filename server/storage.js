import fs from "node:fs";
import path from "node:path";
import crypto from "node:crypto";
import pg from "pg";
import { PGlite } from "@electric-sql/pglite";

export function loadAccess(dataDir) {
  const file = path.join(dataDir, "access.json");
  fs.mkdirSync(dataDir, { recursive: true });
  try {
    fs.writeFileSync(file, JSON.stringify({
      jwtSecret: crypto.randomBytes(32).toString("hex"),
      setupCode: crypto.randomBytes(12).toString("hex")
    }, null, 2), { flag: "wx", mode: 0o600 });
  } catch (error) {
    if (error.code !== "EEXIST") throw error;
  }
  const access = JSON.parse(fs.readFileSync(file, "utf8"));
  const jwtSecret = process.env.JWT_SECRET || access.jwtSecret;
  const setupCode = process.env.SETUP_CODE || access.setupCode;
  if (!jwtSecret || !setupCode) throw new Error("Missing JWT or setup secret");
  return { jwtSecret, setupCode };
}

export function openStorage(dataDir) {
  if (process.env.DATABASE_URL) {
    const pool = new pg.Pool({
      connectionString: process.env.DATABASE_URL,
      max: 10,
      idleTimeoutMillis: 30_000,
      connectionTimeoutMillis: 5_000
    });
    return {
      query: (sql, params) => pool.query(sql, params),
      schema: sql => pool.query(sql),
      close: () => pool.end(),
      async transaction(run) {
        const client = await pool.connect();
        try {
          await client.query("BEGIN");
          const result = await run(client);
          await client.query("COMMIT");
          return result;
        } catch (error) {
          await client.query("ROLLBACK");
          throw error;
        } finally {
          client.release();
        }
      }
    };
  }

  const database = new PGlite(path.join(dataDir, "database"));
  const query = target => async (sql, params) => {
    const result = await target.query(sql, params);
    return { rows: result.rows, rowCount: result.rows.length || result.affectedRows || 0 };
  };
  return {
    query: query(database),
    schema: sql => database.exec(sql),
    close: () => database.close(),
    transaction: run => database.transaction(tx => run({ query: query(tx) }))
  };
}
