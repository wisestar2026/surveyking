import request from './request'

export const fetchCards = (lessonId) => request.get(`/lessons/${lessonId}/cards`)

export const createCard = (lessonId, data) => request.post(`/lessons/${lessonId}/cards`, data)

export const updateCard = (id, data) => request.put(`/cards/${id}`, data)

export const deleteCard = (id) => request.delete(`/cards/${id}`)

export const reorderCards = (data) => request.post('/cards/reorder', data)
