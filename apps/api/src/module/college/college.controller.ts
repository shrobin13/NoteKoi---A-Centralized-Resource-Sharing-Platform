import type { RequestHandler } from "express";
import { requireAuth } from "../../middleware/checkAuth.js";
import { getValidated } from "../../middleware/validateRequest.js";
import { sendResponse } from "../../utils/sendResponse.js";
import * as collegeService from "./college.service.js";
import type { CollegeListQueryInput, CreateCollegeInput, UpdateCollegeInput } from "./college.validation.js";

/** GET /api/v1/colleges */
export const listColleges: RequestHandler = async (req, res) => {
  const { query } = getValidated<unknown, CollegeListQueryInput>(res);
  const result = await collegeService.listColleges(query, req.auth);

  if (Array.isArray(result)) {
    sendResponse(res, { message: "Colleges", data: result, meta: { total: result.length } });
  } else {
    sendResponse(res, { message: "Colleges", data: result.items, meta: { ...result.meta } });
  }
};

/** GET /api/v1/colleges/:id */
export const getCollege: RequestHandler = async (_req, res) => {
  const { params } = getValidated<unknown, unknown, { id: string }>(res);
  const result = await collegeService.getCollege(params.id);

  sendResponse(res, { message: "College", data: result, meta: { departments: result.departments.length } });
};

/** POST /api/v1/colleges */
export const createCollege: RequestHandler = async (req, res) => {
  const { body } = getValidated<CreateCollegeInput>(res);
  const college = await collegeService.createCollege(requireAuth(req), body);

  sendResponse(res, { message: "College created", data: college, statusCode: 201 });
};

/** PATCH /api/v1/colleges/:id */
export const updateCollege: RequestHandler = async (req, res) => {
  const { params, body } = getValidated<UpdateCollegeInput, unknown, { id: string }>(res);
  const college = await collegeService.updateCollege(requireAuth(req), params.id, body);

  sendResponse(res, { message: "College updated", data: college });
};

/** DELETE /api/v1/colleges/:id (soft delete) */
export const deleteCollege: RequestHandler = async (req, res) => {
  const { params } = getValidated<unknown, unknown, { id: string }>(res);
  const college = await collegeService.deactivateCollege(requireAuth(req), params.id);

  sendResponse(res, { message: "College deactivated", data: college });
};

/** POST /api/v1/colleges/:id/departments */
export const adoptDepartment: RequestHandler = async (req, res) => {
  const { params, body } = getValidated<{ departmentId: string }, unknown, { id: string }>(res);
  const department = await collegeService.adoptDepartment(requireAuth(req), params.id, body.departmentId);

  sendResponse(res, { message: "Department adopted", data: department, statusCode: 201 });
};

/** DELETE /api/v1/colleges/:id/departments/:departmentId */
export const dropDepartment: RequestHandler = async (req, res) => {
  const { params } = getValidated<unknown, unknown, { id: string; departmentId: string }>(res);
  const result = await collegeService.dropDepartment(requireAuth(req), params.id, params.departmentId);

  sendResponse(res, { message: "Department removed from the college", data: result });
};

/** GET /api/v1/colleges/:id/departments */
export const listDepartments: RequestHandler = async (_req, res) => {
  const { params } = getValidated<unknown, unknown, { id: string }>(res);
  const result = await collegeService.listDepartmentsOfCollege(params.id);

  sendResponse(res, {
    message: "Departments of the college",
    data: result,
    meta: { total: result.departments.length },
  });
};

