"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { chatApi, searchApi } from "@/lib/api/endpoints";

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
