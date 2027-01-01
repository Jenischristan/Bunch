-- Keep the private bucket and its member-only RLS policies unchanged; only raise
-- the per-object ceiling so 60 MB attachments can be uploaded and downloaded.
update storage.buckets
set file_size_limit = 104857600 -- 100 MiB
where id = 'chat-attachments';
