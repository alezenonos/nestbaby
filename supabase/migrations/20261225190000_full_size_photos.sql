-- Room for photos at the size the camera took them, so that memories print sharp at a print studio: a file may be
-- 10 MB (was 3 MB). A family may still have 50 MB on the server at once, about 13 such photos; the rest wait on the
-- phone, as files leave when the other parent's phone has them.

update storage.buckets set file_size_limit = 10 * 1024 * 1024 where id = 'photos';
