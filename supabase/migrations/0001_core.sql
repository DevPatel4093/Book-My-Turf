create table public.profiles (
  id uuid primary key references auth.users on delete cascade,
  name text not null default 'Player' check (length(name) <= 120),
  phone text not null default '' check (length(phone) <= 30),
  email text not null default '',
  location text not null default '' check (length(location) <= 300),
  is_admin boolean not null default false,
  disabled boolean not null default false
);

create table public.turfs (
  id text primary key,
  name text not null check (name <> ''),
  city text not null,
  area text not null,
  sports text[] not null check (cardinality(sports) > 0),
  price_per_hour int not null check (price_per_hour between 1 and 1000000),
  rating numeric not null default 0 check (rating between 0 and 5),
  distance_km numeric not null default 0 check (distance_km >= 0),
  description text not null default '',
  facilities text[] not null default '{}',
  is_indoor boolean not null default false,
  active boolean not null default true,
  visual_seed int not null default 0,
  image_urls text[] not null default '{}' check (cardinality(image_urls) <= 4),
  opening_hour int not null default 6 check (opening_hour between 0 and 22),
  closing_hour int not null default 23 check (closing_hour between 1 and 23 and closing_hour > opening_hour)
);

create table public.favorites (
  user_id uuid not null references public.profiles on delete cascade,
  turf_id text not null references public.turfs on delete cascade,
  primary key (user_id, turf_id)
);

-- security definer: reads profiles without re-entering its own row-level policies
create function public.is_enabled() returns boolean language sql stable security definer set search_path = '' as
$$ select exists (select 1 from public.profiles where id = auth.uid() and not disabled) $$;

create function public.is_admin() returns boolean language sql stable security definer set search_path = '' as
$$ select exists (select 1 from public.profiles where id = auth.uid() and is_admin and not disabled) $$;

create function public.handle_new_user() returns trigger language plpgsql security definer set search_path = '' as $$
begin
  insert into public.profiles (id, name, email, phone) values (
    new.id,
    left(coalesce(nullif(new.raw_user_meta_data->>'full_name', ''), nullif(new.raw_user_meta_data->>'name', ''), 'Player'), 120),
    lower(coalesce(new.email, '')),
    left(coalesce(new.raw_user_meta_data->>'phone', ''), 30));
  return new;
end $$;
create trigger on_auth_user_created after insert on auth.users for each row execute function public.handle_new_user();

alter table public.profiles enable row level security;
alter table public.turfs enable row level security;
alter table public.favorites enable row level security;

revoke all on public.profiles, public.turfs, public.favorites from anon, authenticated;
grant select on public.profiles to authenticated;
grant update (name, phone, location) on public.profiles to authenticated;
grant select, insert, update, delete on public.turfs to authenticated;
grant select, insert, delete on public.favorites to authenticated;

create policy profiles_read on public.profiles for select to authenticated using (id = auth.uid() or public.is_admin());
create policy profiles_update on public.profiles for update to authenticated
  using (id = auth.uid() and public.is_enabled()) with check (id = auth.uid());
create policy turfs_read on public.turfs for select to authenticated using (public.is_admin() or (active and public.is_enabled()));
create policy turfs_admin on public.turfs for all to authenticated using (public.is_admin()) with check (public.is_admin());
create policy favorites_own on public.favorites for all to authenticated
  using (user_id = auth.uid() and public.is_enabled()) with check (user_id = auth.uid() and public.is_enabled());
