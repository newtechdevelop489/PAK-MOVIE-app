-- ZINDAPAKWATCH Migration 0005: Max 2 Admins Cap, Unlimited Storage Metadata, & Community Shorts/Comments
-- Preserves existing Supabase auth, content, video_assets, and Cloudflare Stream integration.

create table if not exists public.admin_access_seats (
  user_id uuid primary key references public.profiles(id) on delete cascade,
  seat_number smallint not null unique check (seat_number between 1 and 2),
  granted_at timestamptz not null default now()
);

create or replace function public.enforce_max_two_admins()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  current_admin_count integer;
begin
  if new.role = 'admin' and (tg_op = 'INSERT' or coalesce(old.role, '') <> 'admin') then
    select count(*) into current_admin_count
    from public.profiles
    where role = 'admin'
      and id <> new.id;

    if current_admin_count >= 2 then
      raise exception 'ZINDAPAKWATCH allows a maximum of 2 admin accounts.';
    end if;
  end if;
  return new;
end;
$$;

drop trigger if exists trg_enforce_max_two_admins on public.profiles;
create trigger trg_enforce_max_two_admins
before insert or update on public.profiles
for each row execute function public.enforce_max_two_admins();

create table if not exists public.community_short_comments (
  id uuid primary key default gen_random_uuid(),
  short_id text not null,
  author_id uuid not null references public.profiles(id) on delete cascade,
  author_name text not null,
  body text not null check (char_length(body) between 1 and 500),
  created_at timestamptz not null default now()
);

alter table public.admin_access_seats enable row level security;
alter table public.community_short_comments enable row level security;

create policy "admin_seats_admin_or_self" on public.admin_access_seats
  for select using (auth.uid() = user_id or public.is_admin_or_editor());

create policy "short_comments_read_signed_in" on public.community_short_comments
  for select using (auth.role() = 'authenticated');

create policy "short_comments_insert_own" on public.community_short_comments
  for insert with check (auth.uid() = author_id);

create policy "short_comments_delete_own_or_admin" on public.community_short_comments
  for delete using (auth.uid() = author_id or public.is_admin_or_editor());
