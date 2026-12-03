"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { chatApi, conversationsApi, searchApi } from "@/lib/api/endpoints";

export function useChatConversations(query?: string) {
  return useQuery({
    queryKey: ["chat-conversations", query ?? ""],
    queryFn: async () => (await chatApi.listConversations(query)).data,
  });
}

export function useSearchHistory(query?: string) {
  return useQuery({
    queryKey: ["search-history", query ?? ""],
    queryFn: async () => (await searchApi.history(query)).data,
  });
}

export function useRenameConversation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, title }: { id: string; title: string }) => chatApi.renameConversation(id, title),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["chat-conversations"] });
      void queryClient.invalidateQueries({ queryKey: ["conversation"] });
    },
  });
}

export function useDeleteChat() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => chatApi.deleteConversation(id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["chat-conversations"] }),
  });
}

export function useDeleteSearch() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => searchApi.delete(id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["search-history"] }),
  });
}

/** Rename / pin / archive any session (chat or search). */
export function useUpdateSession() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, ...patch }: { id: string; title?: string; pinned?: boolean; archived?: boolean }) =>
      conversationsApi.update(id, patch),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["chat-conversations"] });
      void queryClient.invalidateQueries({ queryKey: ["search-history"] });
      void queryClient.invalidateQueries({ queryKey: ["conversation"] });
    },
  });
}

/** Delete any session (chat or search) through the shared endpoint. */
export function useDeleteSession() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => conversationsApi.remove(id),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["chat-conversations"] });
      void queryClient.invalidateQueries({ queryKey: ["search-history"] });
    },
  });
}
