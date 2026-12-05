import request from './request'

export const fetchLessons = (params) => request.get('/lessons', { params })

export const fetchLesson = (id) => request.get(`/lessons/${id}`)

export const createLesson = (planId, data) => request.post('/lessons', data, { params: { planId } })

export const updateLesson = (id, data) => request.put(`/lessons/${id}`, data)

export const deleteLesson = (id) => request.delete(`/lessons/${id}`)

export const reorderLessons = (data) => request.post('/lessons/reorder', data)

export const submitLesson = (id) => request.post(`/lessons/${id}/submit`)

export const reviewLesson = (id, data) => request.post(`/lessons/${id}/review`, data)

export const withdrawLesson = (id) => request.post(`/lessons/${id}/withdraw`)

export const fetchLessonLogs = (id) => request.get(`/lessons/${id}/logs`)
