-- ==============================================================================
-- Migration 0003: Secure Storage Buckets & Policies
-- (Posters, Thumbnails, WebVTT Subtitles, and Admin Staging)
-- ==============================================================================

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values
    ('posters', 'posters', true, 10485760, array['image/jpeg', 'image/png', 'image/webp']),
    ('thumbnails', 'thumbnails', true, 5242880, array['image/jpeg', 'image/png', 'image/webp']),
    ('subtitles-vtt', 'subtitles-vtt', false, 5242880, array['text/vtt', 'text/plain']),
    ('raw-uploads-staging', 'raw-uploads-staging', false, 52428800, array['image/jpeg', 'image/png', 'text/vtt'])
on conflict (id) do nothing;

-- Public read for posters & thumbnails; admin-only write/update/delete
drop policy if exists "storage_public_artwork_read" on storage.objects;
create policy "storage_public_artwork_read"
    on storage.objects for select
    using (bucket_id in ('posters', 'thumbnails'));

drop policy if exists "storage_authenticated_subtitles_read" on storage.objects;
create policy "storage_authenticated_subtitles_read"
    on storage.objects for select
    using (bucket_id = 'subtitles-vtt' and auth.uid() is not null);

drop policy if exists "storage_admin_insert" on storage.objects;
create policy "storage_admin_insert"
    on storage.objects for insert
    with check (
        bucket_id in ('posters', 'thumbnails', 'subtitles-vtt', 'raw-uploads-staging')
        and public.is_admin()
    );

drop policy if exists "storage_admin_update" on storage.objects;
create policy "storage_admin_update"
    on storage.objects for update
    using (
        bucket_id in ('posters', 'thumbnails', 'subtitles-vtt', 'raw-uploads-staging')
        and public.is_admin()
    );

drop policy if exists "storage_admin_delete" on storage.objects;
create policy "storage_admin_delete"
    on storage.objects for delete
    using (
        bucket_id in ('posters', 'thumbnails', 'subtitles-vtt', 'raw-uploads-staging')
        and public.is_admin()
    );
