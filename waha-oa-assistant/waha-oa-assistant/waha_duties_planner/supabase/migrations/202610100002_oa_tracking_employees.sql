-- Website-only directory. Existing apps continue using employees_cache.json.
begin;
create table public.oa_tracking_admins (
 user_id uuid primary key references auth.users(id) on delete cascade
);
alter table public.oa_tracking_admins enable row level security;
revoke all on public.oa_tracking_admins from anon, authenticated;
grant select on public.oa_tracking_admins to authenticated;
create policy tracking_admin_self on public.oa_tracking_admins for select to authenticated using (user_id = auth.uid());

create table public.oa_tracking_employees (
 employee_id text primary key,
 employee_name text not null,
 employee_code text not null default '',
 id_number text not null default '',
 department_id text not null default '',
 position text not null default '',
 phone_number text not null default '' check (phone_number = '' or phone_number ~ '^\+[1-9][0-9]{7,14}$'),
 updated_at timestamptz not null default now()
);
create unique index oa_tracking_employees_unique_phone on public.oa_tracking_employees(phone_number) where phone_number <> '';
alter table public.oa_tracking_employees enable row level security;
revoke all on public.oa_tracking_employees from anon, authenticated;
grant select on public.oa_tracking_employees to authenticated;
grant update(phone_number) on public.oa_tracking_employees to authenticated;
create policy tracking_employee_admin_read on public.oa_tracking_employees for select to authenticated
 using (exists (select 1 from public.oa_tracking_admins where user_id = auth.uid()));
create policy tracking_employee_admin_update on public.oa_tracking_employees for update to authenticated
 using (exists (select 1 from public.oa_tracking_admins where user_id = auth.uid()))
 with check (exists (select 1 from public.oa_tracking_admins where user_id = auth.uid()));
create function public.set_tracking_employee_updated_at() returns trigger language plpgsql set search_path = public as $$
begin new.updated_at = now(); return new; end;
$$;
create trigger tracking_employee_updated_at before update on public.oa_tracking_employees for each row execute function public.set_tracking_employee_updated_at();

insert into public.oa_tracking_employees(employee_id,employee_name,employee_code,id_number,department_id,position) values
('544', 'Abbas Khudhur Mohsin', 'AL0004', '197501007699', '18', 'Junior Coordinator'),
('551', 'Murtadha Ali Gatee', 'AL0009', '196865969489', '18', 'Junior Coordinator'),
('553', 'Sattar Jabbar Abid', 'AL0011', '198709667648', '18', 'Junior Coordinator'),
('554', 'Ali Salman Alwan', 'AL0012', '1976446032876', '18', 'Junior Coordinator'),
('556', 'Abdul Atheem Thamir', 'AL0014', '199397507396', '18', 'Control Room Professional'),
('562', 'Dhia''a Bader Abid Ali', 'AL0020', '197577062208', '18', 'Junior Coordinator'),
('594', 'Mohammed Mahdi Hameed', 'AL0048', '198698334170', '18', 'Project Management Team Leader'),
('595', 'Hussein Faris Abdullateef', 'AL0049', '198809446098', '18', 'Site Engineering Team Leader'),
('596', 'Sadiq Salim Mane''a', 'AL0050', '199193640910', '18', 'Site Engineering Senior Professional '),
('597', 'Baqer Muqdad Sa''doon Ali', 'AL0051', '199194816116', '18', 'Civil Professional'),
('598', 'Hussien Baqer Mahmood', 'AL0052', '196632665975', '18', 'Civil Senior Professional Assistant'),
('599', 'Mohammed Muter Thijeel', 'AL0053', '198858579974', '18', 'Mechanical Senior Professional Assistant'),
('600', 'Abdul Azeez Jafar Abbas Essa', 'AL0054', '199580948485', '18', 'Civil Professional Assistant'),
('603', 'Tahir Bahlog Jabur', 'AL0055', '197617195478', '18', 'Civil Professional Assistant'),
('605', 'Weam Fadhel Sagit', 'AL0056', '199241849825', '18', 'Project Management Senior Professional'),
('606', 'Bahaa Rahman Khdayer', 'AL0057', '199367356391', '18', 'Corrosion Inspection & recovery Professional Assistant'),
('608', 'Mostafa Nema Rasheed', 'AL0059', '199412987780', '18', 'Planning & Control Professional'),
('614', 'Huda Abid Shniet Kabashi', 'AL0061', '198637058178', '18', 'Chemical Analysis Professional Assistant'),
('615', 'Mohammed Majid Mohammed Nabeeh', 'AL0062', '198368950263', '18', 'Planning & Control Professional'),
('616', 'Takeed Khier Allah Obaid', 'AL0063', '199039764063', '18', 'Electrical & Instrument Junior Professional'),
('617', 'Muhanad Nahidh Abdul Majeed', 'AL0064', '198901622061', '18', ' Corrosion Inspection & Recovery Professional Assistant'),
('760', 'Mortatha Abdul Sahib Abo Alnus', 'AL0192', '198318628061', '18', 'Operator'),
('846', 'Hadi Sayir Gawam', 'AL0339', '198181145918', '18', 'Driver'),
('887', 'Saleem Rasheed Amaish', 'AL0259', '197832357323', '18', 'Driver'),
('888', 'Adel Khayoon Meraid', 'AL0250', '198087969786', '18', 'Driver'),
('891', 'Qasim Sagban Mohammed', 'AL0252', '198842033849', '18', 'Driver'),
('894', 'Haider Sahib Lafta', 'AL0253', '19767575929', '18', 'Driver'),
('909', 'Humood Hassoon Humood', 'AL0254', '19817985403', '18', 'Driver'),
('911', 'Kareem Obaid Arwan', 'AL0255', '196780306306', '18', 'Driver'),
('912', 'Mohannad Latif Alwan', 'AL0256', '198486764117', '18', 'Driver'),
('917', 'Mahdy Abbas Younes', 'AL0258', '197303926528', '18', 'Driver'),
('918', 'Alaa Mohsen Abdul Hussein', 'AL0257', '198076106925', '18', 'Driver'),
('1012', 'Mustafa Gazi Hassan', 'AL0413', '199925772500', '18', 'Junior Chemical Analysis Professional'),
('1013', 'Hassan Hasson Hasan', 'AL0414', '199664528001', '18', 'Junior Civil Professional'),
('1014', 'Ali Hamid Kadhim', 'AL0415', '199872097241', '18', 'Junior Civil Professional'),
('1015', 'Alhassan Jabar Farhan', 'AL0416', '198576271465', '18', 'Junior Corrosion Inspection & Recovery Professional'),
('1016', 'Ali Thamir Khalil', 'AL0417', '199756253046', '18', 'Junior Corrosion Inspection & Recovery Professional'),
('1023', 'Maryam Majid kadhum', 'AL0424', '199906399570', '18', 'Corrosion Inspection & recovery Professional Assistant'),
('1026', 'Hiba Ghanim Ali Kredi', 'AL0427', '199917550639', '18', 'Corrosion Inspection & recovery Professional Assistant'),
('1076', 'Hussein Kamil Salman Brisem', 'L0505', '198933514829', '18', 'Corrosion Inspection & Recovery Junior Professional'),
('1077', 'Mohammed Aaed Abdul-Mohsin', 'L0506', '199845901206', '18', 'Corrosion Inspection & Recovery Junior Professional'),
('1078', 'Salah Hasan Jabar Manthour', 'L0507', '199894768351', '18', 'Corrosion Inspection & Recovery Junior Professional')
on conflict (employee_id) do nothing;
commit;

-- After running, authorize your existing Supabase email-auth user using its UUID
-- from Authentication > Users (replace the placeholder before running separately):
-- insert into public.oa_tracking_admins(user_id) values ('YOUR_AUTH_USER_UUID') on conflict do nothing;
