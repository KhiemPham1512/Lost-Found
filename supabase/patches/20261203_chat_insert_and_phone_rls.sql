-- Existing-project upgrade for audit findings #7 and #8; apply as database owner in a transaction.
-- No table data changes. Safe to apply twice.
begin;

-- #7: clients may only write the columns the app sends; created_at/read_at come from defaults,
-- and an IMAGE message must point at a file in its own conversation uploaded by the sender.
revoke insert on public.messages from authenticated, anon;
grant  insert (conversation_id, sender_id, type, content, image_path) on public.messages to authenticated;

drop policy if exists messages_insert on public.messages;
create policy messages_insert on public.messages
  for insert to authenticated with check (
    sender_id = auth.uid()
    and type in ('TEXT', 'IMAGE')
    and (
      (type = 'TEXT' and image_path is null)
      or (type = 'IMAGE' and image_path like conversation_id::text || '/' || auth.uid()::text || '/%')
    )
    and exists (select 1 from public.conversations c
                where c.id = conversation_id
                  and not c.is_locked
                  and auth.uid() in (c.post_author_id, c.claimant_id))
    and not exists (select 1 from public.profiles pr where pr.id = auth.uid() and pr.is_banned)
  );

-- #8: admins only get the masked phone through the backend, never the full number via REST.
drop policy if exists user_private_select on public.user_private;
create policy user_private_select on public.user_private
  for select to authenticated using (user_id = auth.uid());

commit;
