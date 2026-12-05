import request from './request'

export const fetchGraphSubjects = () => request.get('/graph/subjects')

export const fetchKnowledgeGraph = (params) => request.get('/graph', { params })
