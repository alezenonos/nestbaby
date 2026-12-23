// Removes photo files from the server: of photos that both parents' phones have, and of deleted photos.
// The database starts it every hour (public.start_photo_cleanup) and decides which files go; the
// token it sends is checked by public.photo_files_to_clear. Files are removed through the store, as deleting
// their rows in the database would leave them in it. Logs say how many, never which.
import { createClient } from "npm:@supabase/supabase-js@2.121.0";
import { clearPhotos } from "./clear.mjs";

const server = createClient(
  Deno.env.get("SUPABASE_URL")!,
  JSON.parse(Deno.env.get("SUPABASE_SECRET_KEYS")!)["default"],
  { auth: { persistSession: false } },
);

Deno.serve(async (request) => {
  const token = request.headers.get("x-cleanup-token");
  try {
    const removed = await clearPhotos(
      async () => {
        const { data, error } = await server.rpc("photo_files_to_clear", { token });
        if (error) throw error;
        return data;
      },
      async (names: string[]) => {
        const { data, error } = await server.storage.from("photos").remove(names);
        if (error) throw error;
        return data.length;
      },
    );
    console.log(`photo files removed: ${removed}`);
    return Response.json({ removed });
  } catch (error) {
    console.error(`photo clean-up failed: ${(error as Error).message}`);
    return new Response("failed", { status: 500 });
  }
});
